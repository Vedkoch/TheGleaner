package dev.gleaner.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void createsDefaultsAndKeepsCommentsWhenDryRunChanges() throws Exception {
        ConfigService configs = configs();
        configs.reload();

        Path configFile = tempDir.resolve("config.yml");
        assertTrue(Files.exists(configFile));
        assertTrue(Files.exists(tempDir.resolve("messages.yml")));
        assertTrue(configs.config().general().dryRun());

        configs.setDryRun(false);

        String saved = Files.readString(configFile);
        assertFalse(configs.config().general().dryRun());
        assertTrue(saved.contains("# Fresh installs start in dry run"), saved);
        assertTrue(saved.contains("dry-run: false"), saved);
    }

    @Test
    void failedReloadKeepsPreviousConfigAndMessages() throws Exception {
        ConfigService configs = configs();
        configs.reload();
        GleanerConfig previousConfig = configs.config();
        Messages previousMessages = configs.messages();

        Path configFile = tempDir.resolve("config.yml");
        Files.writeString(configFile, Files.readString(configFile)
                .replace("tick-budget-ms: 2.0", "tick-budget-ms: fast"));

        ConfigValidationException error = assertThrows(ConfigValidationException.class, configs::reload);

        assertTrue(error.getMessage().contains("general.tick-budget-ms"));
        assertSame(previousConfig, configs.config());
        assertSame(previousMessages, configs.messages());
    }

    @Test
    void migrationPreservesEditsAndCommentsWithoutOverwritingOldBackups() throws Exception {
        ConfigService configs = configs();
        configs.reload();

        Path configFile = tempDir.resolve("config.yml");
        String edited = Files.readString(configFile)
                .replace("config-version: 1\n", "")
                .replace("tick-budget-ms: 2.0", "tick-budget-ms: 5.0") + "# custom comment\n";
        Files.writeString(configFile, edited);
        Path firstBackup = tempDir.resolve("config.yml.v0.bak");
        Files.writeString(firstBackup, "older backup");

        configs.reload();

        assertEquals(5.0, configs.config().general().tickBudgetMs());
        String migrated = Files.readString(configFile);
        assertTrue(migrated.contains("config-version: 1"), migrated);
        assertTrue(migrated.contains("tick-budget-ms: 5.0"), migrated);
        assertTrue(migrated.contains("# custom comment"), migrated);
        assertTrue(migrated.contains("# Fresh installs start in dry run"), migrated);
        assertEquals("older backup", Files.readString(firstBackup));
        assertEquals(edited, Files.readString(tempDir.resolve("config.yml.v0-2.bak")));
    }

    private ConfigService configs() {
        return new ConfigService(tempDir,
                name -> ConfigServiceTest.class.getClassLoader().getResourceAsStream(name));
    }
}
