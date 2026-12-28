package dev.gleaner.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class Database implements AutoCloseable {

    public static final int SCHEMA_VERSION = 1;
    private static final String SCHEMA_VERSION_KEY = "schema_version";
    private static final List<SchemaMigration> DEFAULT_MIGRATIONS = List.of(
            // v1 is only the gleaner_meta table, created before the version can be read.
            SchemaMigration.to(1));

    @FunctionalInterface
    public interface Work<T> {
        T run(Connection connection) throws Exception;
    }

    private final Path file;
    private final Logger logger;
    private final ExecutorService executor;
    private final CompletableFuture<Void> ready = new CompletableFuture<>();
    private final int schemaVersion;
    private final List<SchemaMigration> migrations;
    private Connection connection;

    public Database(Path file, Logger logger) {
        this(file, logger, SCHEMA_VERSION, DEFAULT_MIGRATIONS);
    }

    Database(Path file, Logger logger, int schemaVersion, List<SchemaMigration> migrations) {
        if (schemaVersion < 1 || migrations.size() != schemaVersion) {
            throw new IllegalArgumentException("Expected one migration for each schema version up to " + schemaVersion);
        }
        for (int index = 0; index < migrations.size(); index++) {
            if (migrations.get(index).version() != index + 1) {
                throw new IllegalArgumentException("Schema migrations must be ordered from v1 without gaps");
            }
        }
        this.file = file.toAbsolutePath();
        this.logger = logger;
        this.schemaVersion = schemaVersion;
        this.migrations = List.copyOf(migrations);
        this.executor = Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "gleaner-database");
            thread.setDaemon(true);
            return thread;
        });
    }

    public CompletableFuture<Void> start() {
        try {
            executor.execute(() -> {
                try {
                    openAndMigrate();
                    ready.complete(null);
                } catch (Exception e) {
                    ready.completeExceptionally(e);
                }
            });
        } catch (RejectedExecutionException e) {
            ready.completeExceptionally(e);
        }
        return ready;
    }

    public <T> CompletableFuture<T> query(Work<T> work) {
        try {
            return ready.thenApplyAsync(ignored -> {
                Connection active = connection;
                if (active == null) {
                    throw new CompletionException(new SQLException("Database is closed"));
                }
                try {
                    return work.run(active);
                } catch (Exception e) {
                    throw new CompletionException(e);
                }
            }, executor);
        } catch (RejectedExecutionException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    public CompletableFuture<DatabaseHealth> health() {
        return query(this::readHealth).exceptionally(error -> DatabaseHealth.unhealthy(rootMessage(error)));
    }

    @Override
    public void close() {
        if (executor.isShutdown()) {
            return;
        }
        Future<?> closing;
        try {
            closing = executor.submit(this::closeOnDatabaseThread);
        } catch (RejectedExecutionException e) {
            return;
        }
        executor.shutdown();
        try {
            closing.get(10, TimeUnit.SECONDS);
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            executor.shutdownNow();
        } catch (ExecutionException | TimeoutException e) {
            logger.log(Level.WARNING, "Database shutdown did not finish cleanly", e);
            executor.shutdownNow();
        }
    }

    private void openAndMigrate() throws Exception {
        Files.createDirectories(file.getParent());
        Class.forName("org.sqlite.JDBC");
        Connection opened = DriverManager.getConnection("jdbc:sqlite:" + file);
        try {
            configure(opened);
            migrate(opened);
            this.connection = opened;
        } catch (Exception e) {
            try {
                opened.close();
            } catch (SQLException closeError) {
                e.addSuppressed(closeError);
            }
            throw e;
        }
    }

    private static void configure(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA busy_timeout = 5000");
            statement.execute("PRAGMA journal_mode = WAL");
            statement.execute("PRAGMA synchronous = FULL");
            statement.execute("PRAGMA foreign_keys = ON");
        }
    }

    private void migrate(Connection connection) throws SQLException {
        connection.setAutoCommit(false);
        try {
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE TABLE IF NOT EXISTS gleaner_meta ("
                        + "key TEXT PRIMARY KEY NOT NULL, "
                        + "value TEXT NOT NULL)");
            }

            int current = readSchemaVersion(connection);
            if (current > schemaVersion) {
                throw new SQLException("Database schema v" + current
                        + " is newer than supported v" + schemaVersion + "; refusing to modify it");
            }
            if (current < schemaVersion) {
                for (int version = current + 1; version <= schemaVersion; version++) {
                    try (Statement statement = connection.createStatement()) {
                        for (String sql : migrations.get(version - 1).statements()) {
                            statement.execute(sql);
                        }
                    }
                }
                writeSchemaVersion(connection, schemaVersion);
            }
            connection.commit();
        } catch (SQLException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    private static int readSchemaVersion(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT value FROM gleaner_meta WHERE key = ?")) {
            statement.setString(1, SCHEMA_VERSION_KEY);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return 0;
                }
                try {
                    return Integer.parseInt(result.getString(1));
                } catch (NumberFormatException e) {
                    throw new SQLException("gleaner_meta.schema_version is not an integer", e);
                }
            }
        }
    }

    private static void writeSchemaVersion(Connection connection, int version) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO gleaner_meta(key, value) VALUES (?, ?) "
                        + "ON CONFLICT(key) DO UPDATE SET value = excluded.value")) {
            statement.setString(1, SCHEMA_VERSION_KEY);
            statement.setString(2, Integer.toString(version));
            statement.executeUpdate();
        }
    }

    private DatabaseHealth readHealth(Connection active) throws SQLException, IOException {
        long started = System.nanoTime();
        String sqliteVersion;
        String journalMode;
        int schemaVersion;
        try (Statement statement = active.createStatement()) {
            try (ResultSet result = statement.executeQuery("SELECT sqlite_version()")) {
                result.next();
                sqliteVersion = result.getString(1);
            }
            try (ResultSet result = statement.executeQuery("PRAGMA quick_check")) {
                String check = result.next() ? result.getString(1) : "no result";
                if (!"ok".equalsIgnoreCase(check)) {
                    return new DatabaseHealth(false, sqliteVersion, -1, "", 0L, elapsedMillis(started), check);
                }
            }
            try (ResultSet result = statement.executeQuery("PRAGMA journal_mode")) {
                journalMode = result.next() ? result.getString(1) : "";
            }
            schemaVersion = readSchemaVersion(active);
        }
        long size = Files.exists(file) ? Files.size(file) : 0L;
        long latency = elapsedMillis(started);
        boolean healthy = schemaVersion == this.schemaVersion;
        String detail = healthy ? "" : "unexpected schema version " + schemaVersion;
        return new DatabaseHealth(healthy, sqliteVersion, schemaVersion, journalMode, size, latency, detail);
    }

    private void closeOnDatabaseThread() {
        Connection active = connection;
        connection = null;
        if (active == null) {
            return;
        }
        try (Statement statement = active.createStatement()) {
            statement.execute("PRAGMA wal_checkpoint(TRUNCATE)");
        } catch (SQLException e) {
            logger.log(Level.WARNING, "Could not checkpoint the Gleaner database", e);
        }
        try {
            active.close();
        } catch (SQLException e) {
            logger.log(Level.WARNING, "Could not close the Gleaner database", e);
        }
    }

    private static long elapsedMillis(long startedNanos) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNanos);
    }

    private static String rootMessage(Throwable error) {
        Throwable current = error;
        while ((current instanceof CompletionException || current instanceof ExecutionException)
                && current.getCause() != null) {
            current = current.getCause();
        }
        String message = current.getMessage();
        return message == null || message.isBlank() ? current.getClass().getSimpleName() : message;
    }
}
