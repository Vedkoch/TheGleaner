package dev.gleaner.command;

import dev.gleaner.GleanerPlugin;
import dev.gleaner.config.ConfigValidationException;
import dev.gleaner.config.Messages;
import java.io.IOException;
import java.util.List;
import java.util.logging.Level;
import org.bukkit.command.CommandSender;

public final class ReloadCommand implements Subcommand {

    public static final String PERMISSION = "gleaner.admin.reload";

    private final GleanerPlugin plugin;

    public ReloadCommand(GleanerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String name() {
        return "reload";
    }

    @Override
    public String permission() {
        return PERMISSION;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        Messages messages = plugin.configs().messages();
        if (args.length != 0) {
            messages.send(sender, "common.usage", "usage", messages.plainText("command.reload.usage"));
            return;
        }
        try {
            plugin.reloadAll();
            plugin.configs().messages().send(sender, "reload.done");
        } catch (ConfigValidationException | IOException e) {
            plugin.getLogger().warning("Reload rejected: " + e.getMessage());
            sendFailure(sender, e);
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Reload failed", e);
            sendFailure(sender, e);
        }
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        return List.of();
    }

    private void sendFailure(CommandSender sender, Exception error) {
        String reason = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
        plugin.configs().messages().send(sender, "reload.failed", "reason", reason);
    }
}
