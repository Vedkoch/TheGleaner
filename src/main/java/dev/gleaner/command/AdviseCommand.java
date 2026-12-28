package dev.gleaner.command;

import dev.gleaner.config.ConfigService;
import dev.gleaner.config.Messages;
import dev.gleaner.config.ServerConfigAdvisor;
import java.nio.file.Path;
import java.util.List;
import org.bukkit.command.CommandSender;

public final class AdviseCommand implements Subcommand {

    public static final String PERMISSION = "gleaner.admin.advise";

    private final ConfigService configs;
    private final ServerConfigAdvisor advisor;
    private final Path serverRoot;

    public AdviseCommand(ConfigService configs, ServerConfigAdvisor advisor, Path serverRoot) {
        this.configs = configs;
        this.advisor = advisor;
        this.serverRoot = serverRoot;
    }

    @Override
    public String name() {
        return "advise";
    }

    @Override
    public String permission() {
        return PERMISSION;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        Messages messages = configs.messages();
        if (args.length != 0) {
            messages.send(sender, "common.usage", "usage", messages.plainText("command.advise.usage"));
            return;
        }
        for (ServerConfigAdvisor.Advice line : advisor.advise(serverRoot)) {
            messages.send(sender, line.messageKey(), line.placeholders().toArray());
        }
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        return List.of();
    }
}
