package dev.gleaner.command;

import dev.gleaner.config.ConfigService;
import dev.gleaner.config.Messages;
import dev.gleaner.util.DebugLog;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.CommandSender;

public final class DebugCommand implements Subcommand {

    public static final String PERMISSION = "gleaner.admin.debug";
    private static final List<String> OPTIONS = List.of("on", "off");

    private final ConfigService configs;
    private final DebugLog debug;

    public DebugCommand(ConfigService configs, DebugLog debug) {
        this.configs = configs;
        this.debug = debug;
    }

    @Override
    public String name() {
        return "debug";
    }

    @Override
    public String permission() {
        return PERMISSION;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        Messages messages = configs.messages();
        if (args.length == 0) {
            messages.send(sender, debug.enabled() ? "debug.on" : "debug.off");
            return;
        }
        if (args.length != 1) {
            messages.send(sender, "common.usage", "usage", messages.plainText("debug.usage"));
            return;
        }
        if (args[0].equalsIgnoreCase("on")) {
            debug.setEnabled(true);
            messages.send(sender, "debug.on");
        } else if (args[0].equalsIgnoreCase("off")) {
            debug.setEnabled(false);
            messages.send(sender, "debug.off");
        } else {
            messages.send(sender, "common.usage", "usage", messages.plainText("debug.usage"));
        }
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        if (args.length > 1) {
            return List.of();
        }
        String prefix = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String option : OPTIONS) {
            if (option.startsWith(prefix)) {
                matches.add(option);
            }
        }
        return matches;
    }
}
