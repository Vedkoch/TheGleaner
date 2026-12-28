package dev.gleaner.command;

import dev.gleaner.config.ConfigService;
import dev.gleaner.config.Messages;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Logger;
import org.bukkit.command.CommandSender;

public final class DryRunCommand implements Subcommand {

    public static final String PERMISSION = "gleaner.admin.dryrun";
    private static final List<String> OPTIONS = List.of("on", "off");

    private final ConfigService configs;
    private final Logger logger;

    public DryRunCommand(ConfigService configs, Logger logger) {
        this.configs = configs;
        this.logger = logger;
    }

    @Override
    public String name() {
        return "dryrun";
    }

    @Override
    public String permission() {
        return PERMISSION;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        Messages messages = configs.messages();
        if (args.length == 0) {
            sendState(sender, configs.config().general().dryRun());
            return;
        }
        if (args.length != 1) {
            messages.send(sender, "common.usage", "usage", messages.plainText("dryrun.usage"));
            return;
        }
        boolean enable;
        if (args[0].equalsIgnoreCase("on")) {
            enable = true;
        } else if (args[0].equalsIgnoreCase("off")) {
            enable = false;
        } else {
            messages.send(sender, "common.usage", "usage", messages.plainText("dryrun.usage"));
            return;
        }

        if (configs.config().general().dryRun() != enable) {
            try {
                configs.setDryRun(enable);
            } catch (IOException e) {
                String reason = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                configs.messages().send(sender, "common.save-failed", "error", reason);
                return;
            }
            logger.info(messages.plainText(enable ? "console.dry-run-on" : "console.dry-run-off"));
        }
        sendState(sender, enable);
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

    private void sendState(CommandSender sender, boolean enabled) {
        Messages messages = configs.messages();
        messages.send(sender, enabled ? "dryrun.enabled" : "dryrun.disabled");
    }
}
