package dev.gleaner.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class ConfigMigratorTest {

    @Test
    void fillsMissingDefaultsWithoutOverwritingEdits() throws Exception {
        YamlConfiguration defaults = yaml("""
                config-version: 1
                general:
                  dry-run: true
                  tick-budget-ms: 2.0
                nested:
                  list:
                    - a
                    - b
                """);
        YamlConfiguration user = yaml("""
                general:
                  dry-run: false
                """);

        ConfigMigrator.Result result = ConfigMigrator.migrate(
                user, defaults, "config-version", 1, List.of());

        assertTrue(result.changed());
        assertEquals(0, result.fromVersion());
        assertEquals(1, result.config().getInt("config-version"));
        assertFalse(result.config().getBoolean("general.dry-run"));
        assertEquals(2.0, result.config().getDouble("general.tick-budget-ms"));
        assertEquals(List.of("a", "b"), result.config().getStringList("nested.list"));
        assertFalse(user.contains("config-version"), "migration must not mutate the input");

        ConfigMigrator.Result second = ConfigMigrator.migrate(
                result.config(), defaults, "config-version", 1, List.of());
        assertFalse(second.changed());
        assertEquals(1, second.fromVersion());
    }

    @Test
    void appliesMigrationsBeforeFillingDefaults() throws Exception {
        YamlConfiguration defaults = yaml("""
                config-version: 1
                general:
                  tick-budget-ms: 2.0
                  debug: false
                """);
        YamlConfiguration user = yaml("""
                config-version: 0
                general:
                  budget-ms: 5.0
                """);
        ConfigMigration rename = new ConfigMigration() {
            @Override
            public int fromVersion() {
                return 0;
            }

            @Override
            public void apply(YamlConfiguration config) {
                Object old = config.get("general.budget-ms");
                config.set("general.budget-ms", null);
                config.set("general.tick-budget-ms", old);
            }
        };

        ConfigMigrator.Result result = ConfigMigrator.migrate(
                user, defaults, "config-version", 1, List.of(rename));

        assertEquals(1, result.config().getInt("config-version"));
        assertEquals(5.0, result.config().getDouble("general.tick-budget-ms"));
        assertFalse(result.config().contains("general.budget-ms"));
        assertFalse(result.config().getBoolean("general.debug"));
    }

    @Test
    void rejectsNewerFileVersion() throws Exception {
        YamlConfiguration defaults = yaml("config-version: 1\n");
        YamlConfiguration user = yaml("config-version: 2\n");

        ConfigValidationException error = assertThrows(ConfigValidationException.class,
                () -> ConfigMigrator.migrate(user, defaults, "config-version", 1, List.of()));

        assertTrue(error.getMessage().contains("config-version"));
        assertTrue(error.getMessage().contains("newer than supported"));
    }

    @Test
    void rejectsTextVersionAndNamesTheKey() throws Exception {
        YamlConfiguration defaults = yaml("messages-version: 1\n");
        YamlConfiguration user = yaml("messages-version: one\n");

        ConfigValidationException error = assertThrows(ConfigValidationException.class,
                () -> ConfigMigrator.migrate(user, defaults, "messages-version", 1, List.of()));

        assertTrue(error.getMessage().contains("messages-version"));
    }

    private static YamlConfiguration yaml(String text) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(text);
        return yaml;
    }
}
