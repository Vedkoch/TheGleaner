package dev.gleaner.compat;

import dev.gleaner.config.GleanerConfig;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ConflictDetector {

    private ConflictDetector() {
    }

    public static ConflictReport detect(Collection<String> installedPlugins, GleanerConfig.Compat compat) {
        return new ConflictReport(
                match(installedPlugins, compat.itemClearers()),
                match(installedPlugins, compat.villagerOptimizers()),
                match(installedPlugins, compat.mobStackers()));
    }

    private static List<String> match(Collection<String> installedPlugins, List<String> configuredNames) {
        Map<String, String> installedByKey = new HashMap<>();
        for (String installed : installedPlugins) {
            if (installed != null) {
                installedByKey.putIfAbsent(normalize(installed), installed);
            }
        }
        List<String> matches = new ArrayList<>();
        for (String configured : configuredNames) {
            String installed = installedByKey.get(normalize(configured));
            if (installed != null && !matches.contains(installed)) {
                matches.add(installed);
            }
        }
        matches.sort(String.CASE_INSENSITIVE_ORDER);
        return List.copyOf(matches);
    }

    private static String normalize(String name) {
        StringBuilder normalized = new StringBuilder(name.length());
        for (int index = 0; index < name.length(); index++) {
            char character = name.charAt(index);
            if (Character.isLetterOrDigit(character)) {
                normalized.append(Character.toLowerCase(character));
            }
        }
        return normalized.toString().toLowerCase(Locale.ROOT);
    }
}
