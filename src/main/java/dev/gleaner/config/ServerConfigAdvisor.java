package dev.gleaner.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

public final class ServerConfigAdvisor {

    public record Advice(String messageKey, List<Object> placeholders) {

        public static Advice of(String messageKey, Object... placeholders) {
            return new Advice(messageKey, List.of(placeholders));
        }
    }

    public List<Advice> advise(Path serverRoot) {
        List<Advice> advice = new ArrayList<>();
        advice.add(Advice.of("advise.header"));
        advice.add(Advice.of("advise.header-note"));

        adviseSpigot(serverRoot.resolve("spigot.yml"), advice);
        advisePaper(serverRoot.resolve("config").resolve("paper-world-defaults.yml"), advice);

        advice.add(Advice.of("advise.footer"));
        return List.copyOf(advice);
    }

    private void adviseSpigot(Path file, List<Advice> advice) {
        YamlConfiguration yaml = load(file);
        if (yaml == null) {
            if (Files.exists(file)) {
                advice.add(Advice.of("advise.spigot-invalid"));
            } else {
                advice.add(Advice.of("advise.spigot-missing"));
            }
            return;
        }

        String mergePath = "world-settings.default.merge-radius.item";
        Double merge = number(yaml, mergePath);
        if (merge == null) {
            advice.add(Advice.of("advise.setting-missing", "path", mergePath, "file", "spigot.yml"));
        } else {
            advice.add(Advice.of("advise.item-merge-current", "value", format(merge)));
            advice.add(Advice.of(merge < 1.5 ? "advise.item-merge-low" : "advise.item-merge-ok"));
        }

        String despawnPath = "world-settings.default.item-despawn-rate";
        Double despawn = number(yaml, despawnPath);
        if (despawn == null) {
            advice.add(Advice.of("advise.setting-missing", "path", despawnPath, "file", "spigot.yml"));
        } else {
            advice.add(Advice.of("advise.item-despawn-current",
                    "ticks", format(despawn), "minutes", format(despawn / 1200.0)));
            advice.add(Advice.of(despawn > 4800 ? "advise.item-despawn-lower" : "advise.item-despawn-ok"));
        }
    }

    private void advisePaper(Path file, List<Advice> advice) {
        YamlConfiguration yaml = load(file);
        if (yaml == null) {
            if (Files.exists(file)) {
                advice.add(Advice.of("advise.paper-invalid"));
            } else {
                advice.add(Advice.of("advise.paper-missing"));
            }
            return;
        }

        String poiPath = "tick-rates.behavior.villager.validatenearbypoi";
        Double poi = number(yaml, poiPath);
        if (poi == null) {
            advice.add(Advice.of("advise.setting-missing",
                    "path", poiPath, "file", "config/paper-world-defaults.yml"));
        } else {
            advice.add(Advice.of("advise.villager-poi-current", "value", format(poi)));
            advice.add(Advice.of(poi <= 0 ? "advise.villager-poi-suggest" : "advise.villager-poi-ok"));
        }

        String sensorPath = "tick-rates.sensor.villager.secondarypoisensor";
        Double sensor = number(yaml, sensorPath);
        if (sensor == null) {
            advice.add(Advice.of("advise.setting-missing",
                    "path", sensorPath, "file", "config/paper-world-defaults.yml"));
        } else {
            advice.add(Advice.of("advise.villager-sensor-current", "value", format(sensor)));
            advice.add(Advice.of(sensor <= 40 ? "advise.villager-sensor-suggest" : "advise.villager-sensor-ok"));
        }
    }

    private static YamlConfiguration load(Path file) {
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.load(file.toFile());
            return yaml;
        } catch (IOException | InvalidConfigurationException e) {
            return null;
        }
    }

    private static Double number(YamlConfiguration yaml, String path) {
        Object raw = yaml.get(path);
        if (raw instanceof Number number) {
            double value = number.doubleValue();
            if (Double.isFinite(value)) {
                return value;
            }
        }
        return null;
    }

    private static String format(double value) {
        if (value == Math.rint(value)) {
            return Long.toString((long) value);
        }
        String text = String.format(Locale.ROOT, "%.2f", value);
        while (text.endsWith("0")) {
            text = text.substring(0, text.length() - 1);
        }
        if (text.endsWith(".")) {
            text = text.substring(0, text.length() - 1);
        }
        return text;
    }
}
