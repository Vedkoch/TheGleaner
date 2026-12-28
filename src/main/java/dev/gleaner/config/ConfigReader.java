package dev.gleaner.config;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;

final class ConfigReader {

    private final YamlConfiguration yaml;
    private final List<String> errors;

    ConfigReader(YamlConfiguration yaml, List<String> errors) {
        this.yaml = yaml;
        this.errors = errors;
    }

    boolean readBoolean(String path) {
        Object raw = yaml.get(path);
        if (raw instanceof Boolean value) {
            return value;
        }
        return fail(path, "a boolean (true or false)", raw, false);
    }

    int readInt(String path, int min, int max) {
        Object raw = yaml.get(path);
        if (raw instanceof Number number) {
            double value = number.doubleValue();
            if (Double.isFinite(value) && value == Math.rint(value) && value >= min && value <= max) {
                return (int) value;
            }
        }
        return fail(path, "a whole number from " + min + " to " + max, raw, 0);
    }

    double readDouble(String path, double min, double max) {
        Object raw = yaml.get(path);
        if (raw instanceof Number number) {
            double value = number.doubleValue();
            if (Double.isFinite(value) && value >= min && value <= max) {
                return value;
            }
        }
        return fail(path, "a number from " + min + " to " + max, raw, 0.0);
    }

    List<String> readStringList(String path, boolean allowEmpty) {
        Object raw = yaml.get(path);
        if (!(raw instanceof List<?> list)) {
            return fail(path, "a list of text values", raw, List.of());
        }
        if (!allowEmpty && list.isEmpty()) {
            errors.add(path + ": expected at least one entry");
            return List.of();
        }
        List<String> values = new ArrayList<>();
        for (int index = 0; index < list.size(); index++) {
            Object entry = list.get(index);
            if (!(entry instanceof String text) || text.isBlank()) {
                errors.add(path + "[" + index + "]: expected non-empty text, got '" + entry + "'");
                continue;
            }
            values.add(text.trim());
        }
        return List.copyOf(values);
    }

    void error(String path, String expected, Object actual) {
        errors.add(path + ": expected " + expected + ", got '" + actual + "'");
    }

    boolean hasErrors() {
        return !errors.isEmpty();
    }

    private <T> T fail(String path, String expected, Object actual, T fallback) {
        error(path, expected, actual);
        return fallback;
    }
}
