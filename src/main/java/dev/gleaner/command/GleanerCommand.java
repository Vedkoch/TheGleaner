package dev.gleaner.command;

import dev.gleaner.config.ConfigService;
import dev.gleaner.config.Messages;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

public final class GleanerCommand implements CommandExecutor, TabCompleter {

    private final Supplier<Messages> messages;
    private final Map<String, Subcommand> adminSubcommands;

    public GleanerCommand(ConfigService configs, List<Subcommand> adminSubcommands) {
        this(configs::messages, adminSubcommands);
    }

    GleanerCommand(Supplier<Messages> messages, List<Subcommand> adminSubcommands) {
        this.messages = messages;
        Map<String, Subcommand> byName = new TreeMap<>();
        for (Subcommand subcommand : adminSubcommands) {
            byName.put(subcommand.name().toLowerCase(Locale.ROOT), subcommand);
        }
        this.adminSubcommands = Collections.unmodifiableMap(byName);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Messages messages = this.messages.get();
        if (args.length == 0 || (args.length == 1 && args[0].equalsIgnoreCase("admin"))) {
            sendHelp(sender);
            return true;
        }
        if (!args[0].equalsIgnoreCase("admin")) {
            messages.send(sender, "common.unknown-subcommand");
            return true;
        }
        Subcommand subcommand = adminSubcommands.get(args[1].toLowerCase(Locale.ROOT));
        if (subcommand == null) {
            messages.send(sender, "common.unknown-subcommand");
            return true;
        }
        if (!sender.hasPermission(subcommand.permission())) {
            messages.send(sender, "common.no-permission");
            return true;
        }
        subcommand.execute(sender, Arrays.copyOfRange(args, 2, args.length));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 0) {
            return hasAnyAdmin(sender) ? List.of("admin") : List.of();
        }
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            if (hasAnyAdmin(sender) && "admin".startsWith(prefix)) {
                return List.of("admin");
            }
            return List.of();
        }
        if (!args[0].equalsIgnoreCase("admin")) {
            return List.of();
        }
        if (args.length == 2) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            List<String> matches = new ArrayList<>();
            for (Subcommand subcommand : adminSubcommands.values()) {
                if (sender.hasPermission(subcommand.permission())
                        && subcommand.name().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    matches.add(subcommand.name());
                }
            }
            return matches;
        }
        Subcommand subcommand = adminSubcommands.get(args[1].toLowerCase(Locale.ROOT));
        if (subcommand == null || !sender.hasPermission(subcommand.permission())) {
            return List.of();
        }
        return subcommand.complete(sender, Arrays.copyOfRange(args, 2, args.length));
    }

    private void sendHelp(CommandSender sender) {
        Messages messages = this.messages.get();
        List<Subcommand> visible = new ArrayList<>();
        for (Subcommand subcommand : adminSubcommands.values()) {
            if (sender.hasPermission(subcommand.permission())) {
                visible.add(subcommand);
            }
        }
        if (visible.isEmpty()) {
            messages.send(sender, "help.no-commands");
            return;
        }
        messages.send(sender, "help.header");
        for (Subcommand subcommand : visible) {
            messages.send(sender, "help.entry",
                    "command", subcommand.name(),
                    "description", messages.plainText("command." + subcommand.name() + ".description"));
        }
    }

    private boolean hasAnyAdmin(CommandSender sender) {
        for (Subcommand subcommand : adminSubcommands.values()) {
            if (sender.hasPermission(subcommand.permission())) {
                return true;
            }
        }
        return false;
    }
}
