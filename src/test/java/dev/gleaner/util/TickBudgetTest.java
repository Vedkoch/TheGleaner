package dev.gleaner.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TickBudgetTest {

    @Test
    void tracksPeakAndOverrunsPerTick() {
        TickBudget budget = new TickBudget(2.0);

        budget.record(1_500_000L);
        assertTrue(budget.wouldExceed(600_000L));
        assertFalse(budget.wouldExceed(400_000L));
        budget.record(600_000L);
        budget.endTick();

        TickBudget.Snapshot first = budget.snapshot();
        assertEquals(2.1, first.peakTickMs(), 0.0001);
        assertEquals(1, first.overruns());

        budget.record(500_000L);
        budget.endTick();
        assertEquals(1, budget.snapshot().overruns());
        assertEquals(0.5, budget.snapshot().lastTickMs(), 0.0001);
    }
}
