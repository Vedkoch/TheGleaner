package dev.gleaner;

import dev.gleaner.command.AdviseCommand;
import dev.gleaner.command.DebugCommand;
import dev.gleaner.command.DoctorCommand;
import dev.gleaner.command.DryRunCommand;
import dev.gleaner.command.GleanerCommand;
import dev.gleaner.command.ReloadCommand;
import dev.gleaner.command.Subcommand;
import dev.gleaner.compat.ConflictDetector;
import dev.gleaner.compat.ConflictReport;
import dev.gleaner.config.ConfigService;
import dev.gleaner.config.ConfigValidationException;
import dev.gleaner.config.Messages;
import dev.gleaner.config.ServerConfigAdvisor;
import dev.gleaner.storage.Database;
import dev.gleaner.util.DebugLog;
import dev.gleaner.util.TickBudget;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

public final class GleanerPlugin extends JavaPlugin {

    private ConfigService configs;
    private Database database;
    private DebugLog debug;
    private TickBudget budget;
    private ConflictReport conflicts = new ConflictReport(List.of(), List.of(), List.of());

    @Override
    public void onEnable() {
        configs = new ConfigService(this);
        try {
            configs.reload();
        } catch (ConfigValidationException e) {
            for (String error : e.errors()) {
                getLogger().severe("Configuration error: " + error);
            }
            disableSelf();
            return;
        } catch (IOException e) {
            getLogger().log(Level.SEVERE, "Could not read or write configuration files", e);
            disableSelf();
            return;
        }

        debug = new DebugLog(getLogger(), false);
        budget = new TickBudget(configs.config().general().tickBudgetMs());
        applyRuntimeConfig();

        Path serverRoot = getDataFolder().toPath().toAbsolutePath().normalize().getParent().getParent();
        if (!registerCommands(serverRoot)) {
            return;
        }
        logRuntimeState();

        database = new Database(getDataFolder().toPath().resolve("gleaner.db"), getLogger());
        database.start().whenComplete((ignored, error) -> {
            if (error == null) {
                debug.log("Database ready");
                return;
            }
            String reason = rootMessage(error);
            getLogger().severe(configs.messages().plainText("console.database-failed", "error", reason));
            runOnMain(this::disableSelf);
        });
    }

    @Override
    public void onDisable() {
        if (database != null) {
            database.close();
        }
    }

    public void reloadAll() throws ConfigValidationException, IOException {
        configs.reload();
        applyRuntimeConfig();
        logRuntimeState();
    }

    public ConfigService configs() {
        return configs;
    }

    public Database database() {
        return database;
    }

    public TickBudget budget() {
        return budget;
    }

    public ConflictReport conflicts() {
        return conflicts;
    }

    public void runOnMain(Runnable task) {
        if (!isEnabled()) {
            return;
        }
        try {
            getServer().getScheduler().runTask(this, task);
        } catch (RuntimeException e) {
            getLogger().log(Level.FINE, "Skipped main-thread task because the plugin is disabling", e);
        }
    }

    private void applyRuntimeConfig() {
        conflicts = ConflictDetector.detect(
                Arrays.stream(getServer().getPluginManager().getPlugins()).map(Plugin::getName).toList(),
                configs.config().compat());
        debug.setEnabled(configs.config().general().debug());
        budget.setBudgetMs(configs.config().general().tickBudgetMs());
    }

    private boolean registerCommands(Path serverRoot) {
        PluginCommand command = getCommand("gleaner");
        if (command == null) {
            getLogger().severe("Command 'gleaner' is missing from plugin.yml; disabling The Gleaner");
            disableSelf();
            return false;
        }
        List<Subcommand> subcommands = List.of(
                new DoctorCommand(this),
                new AdviseCommand(configs, new ServerConfigAdvisor(), serverRoot),
                new DryRunCommand(configs, getLogger()),
                new ReloadCommand(this),
                new DebugCommand(configs, debug));
        GleanerCommand handler = new GleanerCommand(configs, subcommands);
        command.setExecutor(handler);
        command.setTabCompleter(handler);
        return true;
    }

    private void logRuntimeState() {
        Messages messages = configs.messages();
        String separator = messages.plainText("common.separator");
        if (!conflicts.itemClearers().isEmpty()) {
            getLogger().warning(messages.plainText("console.conflict-gleaning",
                    "plugins", String.join(separator, conflicts.itemClearers())));
        }
        if (!conflicts.villagerOptimizers().isEmpty()) {
            getLogger().warning(messages.plainText("console.conflict-villager-slumber",
                    "plugins", String.join(separator, conflicts.villagerOptimizers())));
        }
        if (!conflicts.mobStackers().isEmpty()) {
            getLogger().warning(messages.plainText("console.conflict-mob-stackers",
                    "plugins", String.join(separator, conflicts.mobStackers())));
        }
        getLogger().info(messages.plainText(configs.config().general().dryRun()
                ? "console.dry-run-on"
                : "console.dry-run-off"));
    }

    private void disableSelf() {
        getServer().getPluginManager().disablePlugin(this);
    }

    private static String rootMessage(Throwable error) {
        Throwable current = error;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        String message = current.getMessage();
        return message == null || message.isBlank() ? current.getClass().getSimpleName() : message;
    }
}
