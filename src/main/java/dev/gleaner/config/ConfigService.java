package dev.gleaner.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.function.Function;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class ConfigService {

    private static final String CONFIG_FILE = "config.yml";
    private static final String MESSAGES_FILE = "messages.yml";
    private static final String CONFIG_VERSION_KEY = "config-version";
    private static final String MESSAGES_VERSION_KEY = "messages-version";
    private static final List<ConfigMigration> NO_MIGRATIONS = List.of();

    private final Path dataFolder;
    private final Path configFile;
    private final Path messagesFile;
    private final Function<String, InputStream> bundledResources;

    private GleanerConfig config;
    private Messages messages;

    public ConfigService(JavaPlugin plugin) {
        this(plugin.getDataFolder().toPath(), plugin::getResource);
    }

    ConfigService(Path dataFolder, Function<String, InputStream> bundledResources) {
        this.dataFolder = dataFolder;
        this.configFile = dataFolder.resolve(CONFIG_FILE);
        this.messagesFile = dataFolder.resolve(MESSAGES_FILE);
        this.bundledResources = bundledResources;
    }

    public void reload() throws ConfigValidationException, IOException {
        Files.createDirectories(dataFolder);
        ensureResource(CONFIG_FILE, configFile);
        ensureResource(MESSAGES_FILE, messagesFile);

        YamlConfiguration configDefaults = loadBundled(CONFIG_FILE);
        YamlConfiguration configUser = loadUser(configFile);
        ConfigMigrator.Result migratedConfig = ConfigMigrator.migrate(
                configUser, configDefaults, CONFIG_VERSION_KEY, GleanerConfig.CONFIG_VERSION, NO_MIGRATIONS);
        GleanerConfig newConfig = GleanerConfig.from(migratedConfig.config());

        YamlConfiguration messagesDefaults = loadBundled(MESSAGES_FILE);
        YamlConfiguration messagesUser = loadUser(messagesFile);
        ConfigMigrator.Result migratedMessages = ConfigMigrator.migrate(
                messagesUser, messagesDefaults, MESSAGES_VERSION_KEY, Messages.MESSAGES_VERSION, NO_MIGRATIONS);
        Messages newMessages = new Messages(migratedMessages.config());

        if (migratedConfig.changed()) {
            backupAndSave(configFile, migratedConfig, CONFIG_FILE);
        }
        if (migratedMessages.changed()) {
            backupAndSave(messagesFile, migratedMessages, MESSAGES_FILE);
        }

        this.config = newConfig;
        this.messages = newMessages;
    }

    public GleanerConfig config() {
        return config;
    }

    public Messages messages() {
        return messages;
    }

    public void setDryRun(boolean dryRun) throws IOException {
        try {
            YamlConfiguration user = loadUser(configFile);
            user.set("general.dry-run", dryRun);
            saveAtomically(configFile, user);
        } catch (ConfigValidationException e) {
            throw new IOException("Configuration is invalid: " + e.getMessage(), e);
        }
        this.config = config.withDryRun(dryRun);
    }

    private void ensureResource(String resourceName, Path target) throws IOException {
        if (Files.exists(target)) {
            return;
        }
        InputStream bundled = bundledResources.apply(resourceName);
        if (bundled == null) {
            throw new IOException("Bundled resource " + resourceName + " is missing");
        }
        try (InputStream stream = bundled) {
            Files.copy(stream, target);
        }
    }

    private YamlConfiguration loadBundled(String resourceName) throws IOException {
        InputStream stream = bundledResources.apply(resourceName);
        if (stream == null) {
            throw new IOException("Bundled resource " + resourceName + " is missing");
        }
        try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return loadYaml(reader, resourceName);
        }
    }

    private YamlConfiguration loadUser(Path file) throws IOException, ConfigValidationException {
        try {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.options().parseComments(true);
            yaml.load(file.toFile());
            return yaml;
        } catch (InvalidConfigurationException e) {
            throw new ConfigValidationException(file.getFileName() + ": invalid YAML: " + e.getMessage());
        }
    }

    private YamlConfiguration loadYaml(java.io.Reader reader, String name) throws IOException {
        try {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.options().parseComments(true);
            yaml.load(reader);
            return yaml;
        } catch (InvalidConfigurationException e) {
            throw new IOException("Bundled resource " + name + " is invalid YAML: " + e.getMessage(), e);
        }
    }

    private void backupAndSave(Path file, ConfigMigrator.Result result, String displayName) throws IOException {
        Path backup = backupPath(file, displayName, result.fromVersion());
        Files.copy(file, backup);
        saveAtomically(file, result.config());
    }

    static Path backupPath(Path file, String displayName, int fromVersion) {
        Path backup = file.resolveSibling(displayName + ".v" + fromVersion + ".bak");
        for (int suffix = 2; Files.exists(backup); suffix++) {
            backup = file.resolveSibling(displayName + ".v" + fromVersion + "-" + suffix + ".bak");
        }
        return backup;
    }

    private void saveAtomically(Path file, YamlConfiguration yaml) throws IOException {
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(temp, yaml.saveToString(), StandardCharsets.UTF_8);
        try {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
