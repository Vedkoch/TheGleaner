package dev.gleaner.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class MessagesTest {

    @Test
    void placeholdersCannotInjectMiniMessageTags() throws Exception {
        Messages messages = bundled();

        String rendered = PlainTextComponentSerializer.plainText()
                .serialize(messages.get("common.usage", "usage", "<red>/gleaner"));

        assertEquals("Usage: <red>/gleaner", rendered);
    }

    @Test
    void missingKeyFailsLoudly() throws Exception {
        Messages messages = bundled();

        assertThrows(IllegalArgumentException.class, () -> messages.get("no.such.key"));
    }

    private static Messages bundled() throws Exception {
        InputStream stream = MessagesTest.class.getClassLoader().getResourceAsStream("messages.yml");
        if (stream == null) {
            throw new IllegalStateException("Missing bundled messages.yml");
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            yaml.load(reader);
        }
        return new Messages(yaml);
    }
}
