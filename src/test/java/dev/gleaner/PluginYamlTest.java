package dev.gleaner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class PluginYamlTest {

    @Test
    void descriptorIsValidAndNamespaced() throws Exception {
        InputStream stream = PluginYamlTest.class.getClassLoader().getResourceAsStream("plugin.yml");
        assertNotNull(stream);
        YamlConfiguration yaml = new YamlConfiguration();
        try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            yaml.load(reader);
        }

        assertEquals("TheGleaner", yaml.getString("name"));
        assertEquals("dev.gleaner.GleanerPlugin", yaml.getString("main"));
        assertEquals("1.21.11", yaml.getString("api-version"));
        assertTrue(yaml.isConfigurationSection("commands.gleaner"));
        assertFalse(yaml.contains("commands.gleaner.aliases"));
        for (String subcommand : new String[] {"doctor", "advise", "dryrun", "reload", "debug"}) {
            assertTrue(yaml.contains("permissions.gleaner.admin." + subcommand), subcommand);
            assertEquals("op", yaml.getString("permissions.gleaner.admin." + subcommand + ".default"));
        }
    }
}
