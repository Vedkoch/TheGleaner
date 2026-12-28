package dev.gleaner.command;

import java.util.List;
import org.bukkit.command.CommandSender;

public interface Subcommand {

    String name();

    String permission();

    void execute(CommandSender sender, String[] args);

    List<String> complete(CommandSender sender, String[] args);
}
