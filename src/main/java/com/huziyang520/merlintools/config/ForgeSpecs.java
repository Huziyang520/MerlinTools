// Registers the two Forge config specs shown by Neo Configuration Screen Port, and keeps their default values in step
// with the old MerlinTools toml files so an upgrade does not reset the switches.

package com.huziyang520.merlintools.config;

import com.huziyang520.merlintools.Constants;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

final class ForgeSpecs {
    static final String CLIENT_FILE = Constants.MOD_ID + "-client.toml";
    static final String COMMON_FILE = Constants.MOD_ID + "-common.toml";

    private static final ForgeSpecBackend CLIENT =
            ForgeSpecBackend.declare("forge client", CLIENT_FILE, seed(ClientConfig.path(), ClientConfig.defaults()),
                    ClientOptions.all());
    private static final ForgeSpecBackend COMMON =
            ForgeSpecBackend.declare("forge common", COMMON_FILE, seed(ServerConfig.path(), ServerConfig.defaults()),
                    ServerOptions.all());

    private ForgeSpecs() {
    }

    static void register() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, CLIENT.spec(), CLIENT_FILE);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, COMMON.spec(), COMMON_FILE);
    }

    static ForgeSpecBackend client() {
        return CLIENT;
    }

    static ForgeSpecBackend common() {
        return COMMON;
    }

    private static Map<String, String> seed(Path path, String defaults) {
        return Files.isRegularFile(path) ? TomlFile.read(path, defaults).values() : Map.of();
    }
}
