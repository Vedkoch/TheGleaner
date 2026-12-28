package dev.gleaner.config;

import org.bukkit.configuration.file.YamlConfiguration;

public interface ConfigMigration {

    int fromVersion();

    void apply(YamlConfiguration config);
}
