package dev.gleaner.config;

import java.util.List;

public final class ConfigValidationException extends Exception {

    private final List<String> errors;

    public ConfigValidationException(String error) {
        this(List.of(error));
    }

    public ConfigValidationException(List<String> errors) {
        super(String.join("; ", errors));
        this.errors = List.copyOf(errors);
    }

    public List<String> errors() {
        return errors;
    }
}
