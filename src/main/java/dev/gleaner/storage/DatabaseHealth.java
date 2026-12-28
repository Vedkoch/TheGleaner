package dev.gleaner.storage;

public record DatabaseHealth(
        boolean healthy,
        String sqliteVersion,
        int schemaVersion,
        String journalMode,
        long sizeBytes,
        long latencyMillis,
        String detail) {

    public static DatabaseHealth unhealthy(String detail) {
        return new DatabaseHealth(false, "", -1, "", 0L, 0L, detail);
    }
}
