package dev.gleaner.compat;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

public record ConflictReport(
        List<String> itemClearers,
        List<String> villagerOptimizers,
        List<String> mobStackers) {

    public ConflictReport {
        itemClearers = List.copyOf(itemClearers);
        villagerOptimizers = List.copyOf(villagerOptimizers);
        mobStackers = List.copyOf(mobStackers);
    }

    public boolean gleaningEnabled() {
        return itemClearers.isEmpty();
    }

    public boolean villagerSlumberEnabled() {
        return villagerOptimizers.isEmpty();
    }

    public boolean stackedMobGuardActive() {
        return !mobStackers.isEmpty();
    }

    public List<String> allMatches() {
        TreeSet<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        names.addAll(itemClearers);
        names.addAll(villagerOptimizers);
        names.addAll(mobStackers);
        return new ArrayList<>(names);
    }
}
