package dev.gleaner.command;

import dev.gleaner.GleanerPlugin;
import dev.gleaner.compat.ConflictReport;
import dev.gleaner.config.Messages;
import dev.gleaner.storage.DatabaseHealth;
import dev.gleaner.util.TickBudget;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;

public final class DoctorCommand implements Subcommand {

    public static final String PERMISSION = "gleaner.admin.doctor";

    private final GleanerPlugin plugin;

    public DoctorCommand(GleanerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String name() {
        return "doctor";
    }

    @Override
    public String permission() {
        return PERMISSION;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        Messages messages = plugin.configs().messages();
        if (args.length != 0) {
            messages.send(sender, "common.usage", "usage", messages.plainText("command.doctor.usage"));
            return;
        }

        String pluginVersion = String.valueOf(plugin.getPluginMeta().getVersion());
        String apiVersion = String.valueOf(plugin.getPluginMeta().getAPIVersion());
        String serverVersion = Bukkit.getMinecraftVersion();
        String brand = Bukkit.getServer().getName();
        boolean dryRun = plugin.configs().config().general().dryRun();
        TickBudget.Snapshot budget = plugin.budget().snapshot();
        ConflictReport conflicts = plugin.conflicts();

        plugin.database().health().whenComplete((health, error) -> {
            DatabaseHealth result = (error != null || health == null)
                    ? DatabaseHealth.unhealthy(error == null || error.getMessage() == null ? "" : error.getMessage())
                    : health;
            plugin.runOnMain(() -> sendReport(sender, messages, pluginVersion, apiVersion, serverVersion, brand,
                    dryRun, budget, conflicts, result));
        });
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        return List.of();
    }

    private static void sendReport(
            CommandSender sender,
            Messages messages,
            String pluginVersion,
            String apiVersion,
            String serverVersion,
            String brand,
            boolean dryRun,
            TickBudget.Snapshot budget,
            ConflictReport conflicts,
            DatabaseHealth health) {
        String separator = messages.plainText("common.separator");
        String onOff = messages.plainText(dryRun ? "common.on" : "common.off");

        messages.send(sender, "doctor.header");
        messages.send(sender, "doctor.version",
                "plugin", pluginVersion,
                "api", apiVersion,
                "server", serverVersion,
                "brand", brand);
        messages.send(sender, "doctor.dryrun", "state", onOff);
        messages.send(sender, "doctor.budget",
                "used", decimal(budget.peakTickMs()),
                "budget", decimal(budget.budgetMs()),
                "overruns", Long.toString(budget.overruns()));

        List<String> matches = conflicts.allMatches();
        if (matches.isEmpty()) {
            messages.send(sender, "doctor.conflicts-none");
        } else {
            messages.send(sender, "doctor.conflicts", "plugins", String.join(separator, matches));
        }

        List<String> disabled = new ArrayList<>();
        if (!conflicts.gleaningEnabled()) {
            disabled.add(messages.plainText("feature.gleaning"));
        }
        if (!conflicts.villagerSlumberEnabled()) {
            disabled.add(messages.plainText("feature.villager-slumber"));
        }
        if (disabled.isEmpty()) {
            messages.send(sender, "doctor.disabled-none");
        } else {
            messages.send(sender, "doctor.disabled", "features", String.join(separator, disabled));
        }

        if (conflicts.mobStackers().isEmpty()) {
            messages.send(sender, "doctor.guard-none");
        } else {
            messages.send(sender, "doctor.guard", "plugins", String.join(separator, conflicts.mobStackers()));
        }

        if (health.healthy()) {
            messages.send(sender, "doctor.database",
                    "version", health.sqliteVersion(),
                    "schema", Integer.toString(health.schemaVersion()),
                    "journal", health.journalMode(),
                    "size", String.format(Locale.ROOT, "%.1f", health.sizeBytes() / 1024.0),
                    "latency", Long.toString(health.latencyMillis()));
        } else {
            String detail = health.detail() == null || health.detail().isBlank()
                    ? messages.plainText("doctor.database-error-fallback")
                    : health.detail();
            messages.send(sender, "doctor.database-bad", "error", detail);
        }
    }

    private static String decimal(double value) {
        return String.format(Locale.ROOT, "%.3f", value);
    }
}
