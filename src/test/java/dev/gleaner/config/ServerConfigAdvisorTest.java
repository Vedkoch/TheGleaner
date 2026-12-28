package dev.gleaner.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ServerConfigAdvisorTest {

    @TempDir
    Path tempDir;

    @Test
    void givesConservativeAdviceAndNeverWritesFiles() throws Exception {
        Path spigot = tempDir.resolve("spigot.yml");
        String spigotText = """
                world-settings:
                  default:
                    merge-radius:
                      item: 0.5
                    item-despawn-rate: 6000
                """;
        Files.writeString(spigot, spigotText);

        Path paper = tempDir.resolve("config").resolve("paper-world-defaults.yml");
        Files.createDirectories(paper.getParent());
        String paperText = """
                tick-rates:
                  behavior:
                    villager:
                      validatenearbypoi: -1
                  sensor:
                    villager:
                      secondarypoisensor: 40
                """;
        Files.writeString(paper, paperText);

        List<ServerConfigAdvisor.Advice> advice = new ServerConfigAdvisor().advise(tempDir);
        List<String> keys = advice.stream().map(ServerConfigAdvisor.Advice::messageKey).toList();
        assertRenders(advice);

        assertTrue(keys.contains("advise.item-merge-current"));
        assertTrue(keys.contains("advise.item-merge-low"));
        assertTrue(keys.contains("advise.item-despawn-lower"));
        assertTrue(keys.contains("advise.villager-poi-suggest"));
        assertTrue(keys.contains("advise.villager-sensor-suggest"));
        assertFalse(keys.contains("advise.spigot-missing"));
        assertFalse(keys.contains("advise.paper-missing"));

        assertEquals(spigotText, Files.readString(spigot));
        assertEquals(paperText, Files.readString(paper));
    }

    @Test
    void reportsMissingFilesWithoutCreatingThem() throws Exception {
        List<ServerConfigAdvisor.Advice> advice = new ServerConfigAdvisor().advise(tempDir);
        List<String> keys = advice.stream().map(ServerConfigAdvisor.Advice::messageKey).toList();
        assertRenders(advice);

        assertTrue(keys.contains("advise.spigot-missing"));
        assertTrue(keys.contains("advise.paper-missing"));
        assertFalse(Files.exists(tempDir.resolve("spigot.yml")));
        assertFalse(Files.exists(tempDir.resolve("config").resolve("paper-world-defaults.yml")));
    }

    @Test
    void leavesAlreadyTunedValuesAlone() throws Exception {
        Files.writeString(tempDir.resolve("spigot.yml"), """
                world-settings:
                  default:
                    merge-radius:
                      item: 2.0
                    item-despawn-rate: 4800
                """);
        Path paper = tempDir.resolve("config").resolve("paper-world-defaults.yml");
        Files.createDirectories(paper.getParent());
        Files.writeString(paper, """
                tick-rates:
                  behavior:
                    villager:
                      validatenearbypoi: 20
                  sensor:
                    villager:
                      secondarypoisensor: 80
                """);

        List<ServerConfigAdvisor.Advice> advice = new ServerConfigAdvisor().advise(tempDir);
        List<String> keys = advice.stream()
                .map(ServerConfigAdvisor.Advice::messageKey)
                .toList();
        assertRenders(advice);

        assertTrue(keys.contains("advise.item-merge-ok"));
        assertTrue(keys.contains("advise.item-despawn-ok"));
        assertTrue(keys.contains("advise.villager-poi-ok"));
        assertTrue(keys.contains("advise.villager-sensor-ok"));
        assertFalse(keys.contains("advise.item-merge-low"));
        assertFalse(keys.contains("advise.villager-sensor-suggest"));
    }

    private static void assertRenders(List<ServerConfigAdvisor.Advice> advice) throws Exception {
        InputStream stream = ServerConfigAdvisorTest.class.getClassLoader().getResourceAsStream("messages.yml");
        if (stream == null) {
            throw new IllegalStateException("Missing bundled messages.yml");
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            yaml.load(reader);
        }
        Messages messages = new Messages(yaml);
        for (ServerConfigAdvisor.Advice line : advice) {
            assertDoesNotThrow(() -> messages.get(line.messageKey(), line.placeholders().toArray()),
                    line.messageKey());
        }
    }
}
