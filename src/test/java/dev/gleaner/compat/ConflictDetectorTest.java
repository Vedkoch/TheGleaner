package dev.gleaner.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.gleaner.config.GleanerConfig;
import java.util.List;
import org.junit.jupiter.api.Test;

class ConflictDetectorTest {

    private static final GleanerConfig.Compat COMPAT = new GleanerConfig.Compat(
            List.of("ClearLag", "FixLag", "LagFixer"),
            List.of("VillagerOptimizer", "BubbleVillagers"),
            List.of("WildStacker", "RoseStacker"));

    @Test
    void matchesNamesIgnoringCaseAndSeparators() {
        ConflictReport report = ConflictDetector.detect(
                List.of("TheGleaner", "clearlag", "Fix_Lag", "VILLAGER-OPTIMIZER", "SomeOtherPlugin"),
                COMPAT);

        assertEquals(List.of("clearlag", "Fix_Lag"), report.itemClearers());
        assertEquals(List.of("VILLAGER-OPTIMIZER"), report.villagerOptimizers());
        assertFalse(report.gleaningEnabled());
        assertFalse(report.villagerSlumberEnabled());
        assertFalse(report.stackedMobGuardActive());
        assertTrue(report.mobStackers().isEmpty());
    }

    @Test
    void healthyServerKeepsAllFeatures() {
        ConflictReport report = ConflictDetector.detect(List.of("TheGleaner", "Essentials"), COMPAT);

        assertTrue(report.gleaningEnabled());
        assertTrue(report.villagerSlumberEnabled());
        assertFalse(report.stackedMobGuardActive());
        assertTrue(report.allMatches().isEmpty());
    }

    @Test
    void stackerOnlyActivatesGuardNotDisable() {
        ConflictReport report = ConflictDetector.detect(List.of("WildStacker"), COMPAT);

        assertTrue(report.gleaningEnabled());
        assertTrue(report.villagerSlumberEnabled());
        assertTrue(report.stackedMobGuardActive());
        assertEquals(List.of("WildStacker"), report.mobStackers());
        assertEquals(List.of("WildStacker"), report.allMatches());
    }
}
