package net.gasharaujo.pylonintegrations;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.slf4j.Logger;

public final class IntegrationConfig {
    public static final String ID = "gash_super_pylons_integrations";
    static final Logger LOGGER = LogUtils.getLogger();
    private static final Properties OPTIONS = new Properties();

    private IntegrationConfig() {}

    public static void load(Path directory) {
        Path file = directory.resolve(ID + ".properties");
        try {
            Files.createDirectories(directory);
            if (Files.notExists(file)) {
                var defaults = new Properties();
                defaults.setProperty("create", "true");
                defaults.setProperty("iron_pedestals", "true");
                defaults.setProperty("botania", "true");
                for (CreateMachine machine : CreateMachine.values()) {
                    defaults.setProperty("create." + machine.configName(), "true");
                }
                for (BotaniaMachine machine : BotaniaMachine.values()) defaults.setProperty(machine.configKey(), "true");
                try (var out = Files.newBufferedWriter(file)) {
                    defaults.store(out, "Set an integration or a machine to false and restart Minecraft.");
                }
            }
            try (var in = Files.newBufferedReader(file)) {
                OPTIONS.load(in);
            }
        } catch (IOException | IllegalArgumentException exception) {
            LOGGER.error("Could not read {}", file, exception);
        }
    }

    static boolean enabled(String key) {
        return !OPTIONS.getProperty(key, "true").trim().equalsIgnoreCase("false");
    }
}
