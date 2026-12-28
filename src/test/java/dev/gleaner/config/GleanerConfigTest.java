package dev.gleaner.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class GleanerConfigTest {

    @Test
    void bundledConfigAndMessagesAreValid() throws Exception {
        GleanerConfig config = GleanerConfig.from(bundled("config.yml"));

        assertTrue(config.general().dryRun());
        assertEquals(2.0, config.general().tickBudgetMs());
        assertEquals(14, config.gleaning().keepDays());
        assertEquals(120, config.gleaning().wearyAgeSeconds());
        assertEquals(List.of("COW", "PIG", "MOOSHROOM"), config.slumber().animalTypes());
        assertFalse(config.memory().revealPlayerNames());
        assertEquals(32, config.signs().maxDisplayEntities());

        assertDoesNotThrow(() -> new Messages(bundled("messages.yml")));
    }

    @Test
    void badNumberNamesItsKey() throws Exception {
        YamlConfiguration yaml = bundled("config.yml");
        yaml.set("general.tick-budget-ms", "fast");

        ConfigValidationException error = assertThrows(ConfigValidationException.class,
                () -> GleanerConfig.from(yaml));

        assertTrue(error.errors().stream().anyMatch(message -> message.startsWith("general.tick-budget-ms:")));
    }

    @Test
    void outOfOrderThresholdsAreRejected() throws Exception {
        YamlConfiguration yaml = bundled("config.yml");
        yaml.set("load.thresholds.weary", 10.0);

        ConfigValidationException error = assertThrows(ConfigValidationException.class,
                () -> GleanerConfig.from(yaml));

        assertTrue(error.errors().stream().anyMatch(message -> message.startsWith("load.thresholds.weary:")));
    }

    @Test
    void badWorkHoursNameTheKey() throws Exception {
        YamlConfiguration yaml = bundled("config.yml");
        yaml.set("slumber.work-end-tick", 1000);

        ConfigValidationException error = assertThrows(ConfigValidationException.class,
                () -> GleanerConfig.from(yaml));

        assertTrue(error.errors().stream().anyMatch(message -> message.startsWith("slumber.work-end-tick:")));
    }

    @Test
    void missingMessageNamesItsKey() throws Exception {
        YamlConfiguration yaml = bundled("messages.yml");
        yaml.set("doctor.header", null);

        ConfigValidationException error = assertThrows(ConfigValidationException.class, () -> new Messages(yaml));

        assertTrue(error.errors().stream().anyMatch(message -> message.startsWith("doctor.header:")));
    }

    private static YamlConfiguration bundled(String name) throws Exception {
        InputStream stream = GleanerConfigTest.class.getClassLoader().getResourceAsStream(name);
        if (stream == null) {
            throw new IllegalStateException("Missing bundled resource " + name);
        }
        try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.load(reader);
            return yaml;
        }
    }
}
