package dev.gleaner.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DatabaseTest {

    private static final Logger LOGGER = Logger.getLogger("GleanerDatabaseTest");

    @TempDir
    Path tempDir;

    @Test
    void startsMigratesAndReportsHealthOffMainThread() throws Exception {
        Path file = tempDir.resolve("gleaner.db");
        Database database = new Database(file, LOGGER);
        try {
            database.start().get(10, TimeUnit.SECONDS);

            String threadName = database.query(connection -> Thread.currentThread().getName())
                    .get(10, TimeUnit.SECONDS);
            assertEquals("gleaner-database", threadName);

            String schema = database.query(DatabaseTest::readSchemaVersion).get(10, TimeUnit.SECONDS);
            assertEquals("1", schema);

            DatabaseHealth health = database.health().get(10, TimeUnit.SECONDS);
            assertTrue(health.healthy());
            assertEquals(1, health.schemaVersion());
            assertEquals("wal", health.journalMode().toLowerCase(Locale.ROOT));
            assertFalse(health.sqliteVersion().isBlank());
            assertTrue(health.sizeBytes() > 0);
        } finally {
            database.close();
        }

        Database reopened = new Database(file, LOGGER);
        try {
            reopened.start().get(10, TimeUnit.SECONDS);
            assertTrue(reopened.health().get(10, TimeUnit.SECONDS).healthy());
        } finally {
            reopened.close();
        }
    }

    @Test
    void refusesNewerSchemaWithoutModifyingIt() throws Exception {
        Path file = tempDir.resolve("newer.db");
        Class.forName("org.sqlite.JDBC");
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file);
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE gleaner_meta (key TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL)");
            statement.execute("INSERT INTO gleaner_meta(key, value) VALUES ('schema_version', '99')");
        }

        Database database = new Database(file, LOGGER);
        try {
            ExecutionException error = assertThrows(ExecutionException.class,
                    () -> database.start().get(10, TimeUnit.SECONDS));
            assertTrue(error.getCause().getMessage().contains("newer than supported"));

            DatabaseHealth health = database.health().get(10, TimeUnit.SECONDS);
            assertFalse(health.healthy());

            try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file);
                 Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery(
                         "SELECT value FROM gleaner_meta WHERE key = 'schema_version'")) {
                assertTrue(result.next());
                assertEquals("99", result.getString(1));
            }
        } finally {
            database.close();
        }
    }

    @Test
    void appliesOrderedSchemaMigrations() throws Exception {
        Path file = tempDir.resolve("migrations.db");
        Database database = new Database(file, LOGGER, 2, List.of(
                SchemaMigration.to(1, "CREATE TABLE gleaner_test_items (id INTEGER PRIMARY KEY)"),
                SchemaMigration.to(2, "ALTER TABLE gleaner_test_items ADD COLUMN label TEXT")));
        try {
            database.start().get(10, TimeUnit.SECONDS);

            assertEquals("2", database.query(DatabaseTest::readSchemaVersion).get(10, TimeUnit.SECONDS));
            int columns = database.query(connection -> {
                try (Statement statement = connection.createStatement();
                     ResultSet result = statement.executeQuery("PRAGMA table_info(gleaner_test_items)")) {
                    int count = 0;
                    while (result.next()) {
                        count++;
                    }
                    return count;
                }
            }).get(10, TimeUnit.SECONDS);
            assertEquals(2, columns);

            DatabaseHealth health = database.health().get(10, TimeUnit.SECONDS);
            assertTrue(health.healthy());
            assertEquals(2, health.schemaVersion());
        } finally {
            database.close();
        }
    }

    @Test
    void failedMigrationRollsBackAndCanRetry() throws Exception {
        Path file = tempDir.resolve("rollback.db");
        Database broken = new Database(file, LOGGER, 2, List.of(
                SchemaMigration.to(1, "CREATE TABLE gleaner_rollback (id INTEGER)"),
                SchemaMigration.to(2, "NOT VALID SQL")));
        try {
            ExecutionException error = assertThrows(ExecutionException.class,
                    () -> broken.start().get(10, TimeUnit.SECONDS));
            assertTrue(error.getCause().getMessage() != null);
        } finally {
            broken.close();
        }

        Database healthy = new Database(file, LOGGER);
        try {
            healthy.start().get(10, TimeUnit.SECONDS);
            assertTrue(healthy.health().get(10, TimeUnit.SECONDS).healthy());
            assertEquals(0, healthy.query(connection -> {
                try (Statement statement = connection.createStatement();
                     ResultSet result = statement.executeQuery(
                             "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = 'gleaner_rollback'")) {
                    return result.next() ? result.getInt(1) : -1;
                }
            }).get(10, TimeUnit.SECONDS));
        } finally {
            healthy.close();
        }
        assertThrows(IllegalArgumentException.class,
                () -> new Database(file, LOGGER, 2, List.of(SchemaMigration.to(1))));
    }

    private static String readSchemaVersion(Connection connection) throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT value FROM gleaner_meta WHERE key = 'schema_version'")) {
            if (!result.next()) {
                return "";
            }
            return result.getString(1);
        }
    }
}
