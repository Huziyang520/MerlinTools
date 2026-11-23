// The Forge store for MerlinTools's switches: one spec per half, read through the same ConfigReader as the toml files.
// Values seed from the old toml files so an existing installation keeps its settings when the spec files are first written.

package com.huziyang520.merlintools.config;

import com.huziyang520.merlintools.content.ContentError;
import com.huziyang520.merlintools.util.MerlinColor;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraftforge.common.ForgeConfigSpec;

final class ForgeSpecBackend implements ConfigBackend {
    private final String name;
    private final String fileName;
    private final Map<String, String> seed;
    private final Map<String, ConfigOption> options = new LinkedHashMap<>();
    private final Map<String, ForgeConfigSpec.ConfigValue<?>> values = new LinkedHashMap<>();
    private final Map<String, int[]> ranges = new LinkedHashMap<>();
    private final ForgeConfigSpec spec;

    private ForgeSpecBackend(String name, String fileName, Map<String, String> seed, List<ConfigOption> definitions) {
        this.name = name;
        this.fileName = fileName;
        this.seed = Map.copyOf(seed);
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        String section = null;
        for (ConfigOption option : definitions) {
            if (!option.section().equals(section)) {
                if (section != null) {
                    builder.pop();
                }
                builder.push(option.section());
                section = option.section();
            }
            builder.translation(option.labelKey());
            String path = option.key().substring(option.section().length() + 1);
            String current = this.seed.getOrDefault(option.key(), option.defaultValue());
            switch (option.kind()) {
                case BOOLEAN -> this.values.put(option.key(), builder.define(path, Boolean.parseBoolean(current)));
                case INTEGER -> {
                    int value = Math.max(option.intMin(), Math.min(option.intMax(),
                            integer(current, option.defaultInt())));
                    this.values.put(option.key(), builder.defineInRange(path, value, option.intMin(), option.intMax()));
                    this.ranges.put(option.key(), new int[] {option.intMin(), option.intMax()});
                }
                case DECIMAL -> {
                    double value = Math.max(option.min(), Math.min(option.max(),
                            decimal(current, option.defaultDouble())));
                    this.values.put(option.key(), builder.defineInRange(path, value, option.min(), option.max()));
                }
                case COLOUR, TEXT -> this.values.put(option.key(), builder.define(path, current));
            }
            this.options.put(option.key(), option);
        }
        if (section != null) {
            builder.pop();
        }
        this.spec = builder.build();
    }

    static ForgeSpecBackend declare(String name, String fileName, Map<String, String> seed,
                                    List<ConfigOption> definitions) {
        return new ForgeSpecBackend(name, fileName, seed, definitions);
    }

    ForgeConfigSpec spec() {
        return this.spec;
    }

    String fileName() {
        return this.fileName;
    }

    @Override
    public ConfigReader view() {
        return new View(this);
    }

    @Override
    public void write(String key, String value) {
        if (!this.spec.isLoaded()) {
            return;
        }
        ForgeConfigSpec.ConfigValue<?> target = this.values.get(key);
        if (target == null) {
            return;
        }
        Object converted = convert(key, target, value);
        if (converted != null) {
            setUnchecked(target, converted);
        }
    }

    @Override
    public void save() {
        if (this.spec.isLoaded()) {
            this.spec.save();
        }
    }

    @Override
    public String name() {
        return this.name;
    }

    private Object convert(String key, ForgeConfigSpec.ConfigValue<?> value, String raw) {
        Object fallback = value.getDefault();
        try {
            if (fallback instanceof Boolean) {
                if ("true".equalsIgnoreCase(raw)) {
                    return Boolean.TRUE;
                }
                if ("false".equalsIgnoreCase(raw)) {
                    return Boolean.FALSE;
                }
                return null;
            }
            if (fallback instanceof Integer) {
                int read = Integer.parseInt(raw.trim());
                int[] range = this.ranges.get(key);
                if (range == null) {
                    return read;
                }
                return Math.max(range[0], Math.min(range[1], read));
            }
            if (fallback instanceof Double) {
                return Double.parseDouble(raw.trim());
            }
            if (fallback instanceof String) {
                return raw;
            }
        } catch (NumberFormatException exception) {
            return null;
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static void setUnchecked(ForgeConfigSpec.ConfigValue<?> value, Object newOne) {
        ((ForgeConfigSpec.ConfigValue<Object>) value).set(newOne);
    }

    private static int integer(String raw, int fallback) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    private static double decimal(String raw, double fallback) {
        try {
            return Double.parseDouble(raw.trim());
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    private record View(ForgeSpecBackend backend) implements ConfigReader {
        private Object raw(String key) {
            ForgeConfigSpec.ConfigValue<?> value = this.backend.values.get(key);
            if (value != null && this.backend.spec.isLoaded()) {
                return value.get();
            }
            ConfigOption option = this.backend.options.get(key);
            if (option == null) {
                return null;
            }
            String text = this.backend.seed.getOrDefault(key, option.defaultValue());
            return switch (option.kind()) {
                case BOOLEAN -> Boolean.parseBoolean(text);
                case INTEGER -> integer(text, option.defaultInt());
                case DECIMAL -> decimal(text, option.defaultDouble());
                case COLOUR, TEXT -> text;
            };
        }

        @Override
        public boolean getBoolean(String key, boolean fallback) {
            Object value = raw(key);
            return value instanceof Boolean read ? read : fallback;
        }

        @Override
        public int getInt(String key, int fallback, int min, int max) {
            Object value = raw(key);
            if (value instanceof Integer read) {
                return read < min || read > max ? fallback : read;
            }
            return fallback;
        }

        @Override
        public double getDouble(String key, double fallback, double min, double max) {
            Object value = raw(key);
            if (value instanceof Double read) {
                return read < min || read > max ? fallback : read;
            }
            return fallback;
        }

        @Override
        public int getColor(String key, int fallback) {
            Object value = raw(key);
            return value instanceof String text ? MerlinColor.parse(text).orElse(fallback) : fallback;
        }

        @Override
        public String getString(String key, String fallback) {
            Object value = raw(key);
            return value instanceof String text ? text : fallback;
        }

        @Override
        public List<ContentError> errors() {
            return List.of();
        }
    }
}
