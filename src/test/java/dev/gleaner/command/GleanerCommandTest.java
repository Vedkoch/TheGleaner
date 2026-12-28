package dev.gleaner.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.gleaner.config.Messages;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class GleanerCommandTest {

    @Test
    void filtersHelpAndCompletionByPermission() throws Exception {
        TestSubcommand doctor = new TestSubcommand("doctor", "gleaner.admin.doctor");
        TestSubcommand reload = new TestSubcommand("reload", "gleaner.admin.reload");
        GleanerCommand command = command(doctor, reload);
        List<String> messages = new ArrayList<>();
        CommandSender operator = sender(Set.of("gleaner.admin.doctor"), messages);
        CommandSender nobody = sender(Set.of(), new ArrayList<>());

        command.onCommand(operator, null, "gleaner", new String[0]);
        assertTrue(messages.stream().anyMatch(line -> line.contains("/gleaner admin doctor")));
        assertFalse(messages.stream().anyMatch(line -> line.contains("reload")));

        assertEquals(List.of("admin"), command.onTabComplete(operator, null, "gleaner", new String[] {""}));
        assertEquals(List.of("doctor"), command.onTabComplete(operator, null, "gleaner", new String[] {"admin", ""}));
        assertEquals(List.of(), command.onTabComplete(operator, null, "gleaner", new String[] {"admin", "rel"}));
        assertEquals(List.of("arg"), command.onTabComplete(operator, null, "gleaner",
                new String[] {"admin", "doctor", ""}));
        assertEquals(List.of(), command.onTabComplete(nobody, null, "gleaner", new String[] {""}));
    }

    @Test
    void dispatchesSubcommandWithRemainingArgs() throws Exception {
        TestSubcommand doctor = new TestSubcommand("doctor", "gleaner.admin.doctor");
        GleanerCommand command = command(doctor);
        CommandSender operator = sender(Set.of("gleaner.admin.doctor"), new ArrayList<>());

        command.onCommand(operator, null, "gleaner", new String[] {"ADMIN", "Doctor", "extra"});

        assertEquals(1, doctor.calls.size());
        assertEquals(List.of("extra"), doctor.calls.get(0));
    }

    @Test
    void rejectsUnknownSubcommandsAndMissingPermissions() throws Exception {
        TestSubcommand doctor = new TestSubcommand("doctor", "gleaner.admin.doctor");
        GleanerCommand command = command(doctor);

        List<String> unknownMessages = new ArrayList<>();
        command.onCommand(sender(Set.of("gleaner.admin.doctor"), unknownMessages), null, "gleaner", new String[] {"nope"});
        assertEquals(1, unknownMessages.size());
        assertTrue(unknownMessages.get(0).contains("Unknown subcommand"));
        assertTrue(doctor.calls.isEmpty());

        List<String> deniedMessages = new ArrayList<>();
        command.onCommand(sender(Set.of(), deniedMessages), null, "gleaner",
                new String[] {"admin", "doctor"});
        assertEquals(1, deniedMessages.size());
        assertTrue(deniedMessages.get(0).contains("do not have permission"));
        assertTrue(doctor.calls.isEmpty());
    }

    private static GleanerCommand command(Subcommand... subcommands) throws Exception {
        return new GleanerCommand(() -> messages(), List.of(subcommands));
    }

    private static Messages messages() {
        try {
            InputStream stream = GleanerCommandTest.class.getClassLoader().getResourceAsStream("messages.yml");
            if (stream == null) {
                throw new IllegalStateException("Missing bundled messages.yml");
            }
            YamlConfiguration yaml = new YamlConfiguration();
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                yaml.load(reader);
            }
            return new Messages(yaml);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static CommandSender sender(Set<String> permissions, List<String> messages) {
        return (CommandSender) Proxy.newProxyInstance(
                GleanerCommandTest.class.getClassLoader(),
                new Class<?>[] {CommandSender.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("hasPermission") && args != null && args.length == 1
                            && args[0] instanceof String permission) {
                        return permissions.contains(permission);
                    }
                    if (method.getName().equals("sendMessage") && args != null && args.length == 1
                            && args[0] instanceof Component component) {
                        messages.add(PlainTextComponentSerializer.plainText().serialize(component));
                        return null;
                    }
                    if (method.getName().equals("toString")) {
                        return "TestSender";
                    }
                    if (method.getName().equals("hashCode")) {
                        return System.identityHashCode(proxy);
                    }
                    if (method.getName().equals("equals")) {
                        return proxy == args[0];
                    }
                    Class<?> type = method.getReturnType();
                    if (type == boolean.class) {
                        return false;
                    }
                    if (type == int.class) {
                        return 0;
                    }
                    return null;
                });
    }

    private static final class TestSubcommand implements Subcommand {

        private final String name;
        private final String permission;
        private final List<List<String>> calls = new ArrayList<>();

        private TestSubcommand(String name, String permission) {
            this.name = name;
            this.permission = permission;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public String permission() {
            return permission;
        }

        @Override
        public void execute(CommandSender sender, String[] args) {
            calls.add(List.of(args));
        }

        @Override
        public List<String> complete(CommandSender sender, String[] args) {
            return List.of("arg");
        }
    }
}
