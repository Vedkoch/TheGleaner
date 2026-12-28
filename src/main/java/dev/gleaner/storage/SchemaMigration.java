package dev.gleaner.storage;

import java.util.List;

public record SchemaMigration(int version, List<String> statements) {

    public SchemaMigration {
        if (version < 1) {
            throw new IllegalArgumentException("Schema version must be positive");
        }
        statements = List.copyOf(statements);
    }

    public static SchemaMigration to(int version, String... statements) {
        return new SchemaMigration(version, List.of(statements));
    }
}
