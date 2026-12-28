package dev.gleaner.util;

public final class TickBudget {

    public record Snapshot(double budgetMs, double lastTickMs, double peakTickMs, long overruns) {
    }

    private double budgetMs;
    private double currentTickMs;
    private double lastTickMs;
    private double peakTickMs;
    private long overruns;

    public TickBudget(double budgetMs) {
        this.budgetMs = budgetMs;
    }

    public void setBudgetMs(double budgetMs) {
        this.budgetMs = budgetMs;
    }

    public void record(long nanos) {
        currentTickMs += nanos / 1_000_000.0;
    }

    public void endTick() {
        lastTickMs = currentTickMs;
        if (currentTickMs > peakTickMs) {
            peakTickMs = currentTickMs;
        }
        if (currentTickMs > budgetMs) {
            overruns++;
        }
        currentTickMs = 0.0;
    }

    public double usedThisTickMs() {
        return currentTickMs;
    }

    public boolean wouldExceed(long nanos) {
        return currentTickMs + nanos / 1_000_000.0 > budgetMs;
    }

    public synchronized Snapshot snapshot() {
        return new Snapshot(budgetMs, lastTickMs, peakTickMs, overruns);
    }
}
