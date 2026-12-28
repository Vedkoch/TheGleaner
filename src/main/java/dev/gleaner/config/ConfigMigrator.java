package dev.gleaner.config;

import java.util.List;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

public final class ConfigMigrator {

    private ConfigMigrator() {
    }

    public record Result(YamlConfiguration config, int fromVersion, boolean changed) {
    }

    public static Result migrate(
            YamlConfiguration user,
            YamlConfiguration defaults,
            String versionKey,
            int targetVersion,
            List<ConfigMigration> migrations) throws ConfigValidationException {
        int current = readVersion(user, versionKey);
        if (current < 0) {
            throw new ConfigValidationException(versionKey + ": file version " + current + " is not valid");
        }
        if (current > targetVersion) {
            throw new ConfigValidationException(versionKey + ": file version " + current
                    + " is newer than supported version " + targetVersion);
        }

        YamlConfiguration work = copy(user);
        boolean changed = false;

        for (int version = current; version < targetVersion; version++) {
            for (ConfigMigration migration : migrations) {
                if (migration.fromVersion() == version) {
                    migration.apply(work);
                    changed = true;
                }
            }
            if (!Integer.valueOf(version + 1).equals(work.get(versionKey))) {
                work.set(versionKey, version + 1);
                changed = true;
            }
        }

        if (mergeDefaults(work, defaults)) {
            changed = true;
        }
        if (!Integer.valueOf(targetVersion).equals(work.get(versionKey))) {
            work.set(versionKey, targetVersion);
            changed = true;
        }

        return new Result(work, current, changed);
    }

    private static int readVersion(YamlConfiguration config, String versionKey) throws ConfigValidationException {
        Object raw = config.get(versionKey);
        if (raw == null) {
            return 0;
        }
        if (raw instanceof Integer value) {
            return value;
        }
        if (raw instanceof Long value && value >= Integer.MIN_VALUE && value <= Integer.MAX_VALUE) {
            return value.intValue();
        }
        throw new ConfigValidationException(versionKey + ": expected an integer, got '" + raw + "'");
    }

    private static YamlConfiguration copy(YamlConfiguration source) throws ConfigValidationException {
        YamlConfiguration copy = new YamlConfiguration();
        copy.options().parseComments(true);
        try {
            copy.loadFromString(source.saveToString());
            return copy;
        } catch (InvalidConfigurationException e) {
            throw new ConfigValidationException("could not copy YAML: " + e.getMessage());
        }
    }

    private static boolean mergeDefaults(YamlConfiguration target, YamlConfiguration defaults) {
        boolean changed = false;
        for (String path : defaults.getKeys(true)) {
            if (defaults.isConfigurationSection(path)) {
                continue;
            }
            if (!target.contains(path)) {
                target.set(path, defaults.get(path));
                changed = true;
            }
        }
        return changed;
    }
}
