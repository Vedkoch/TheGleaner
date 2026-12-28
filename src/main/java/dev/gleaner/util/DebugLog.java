package dev.gleaner.util;

import java.util.logging.Logger;

public final class DebugLog {

    private final Logger logger;
    private volatile boolean enabled;

    public DebugLog(Logger logger, boolean enabled) {
        this.logger = logger;
        this.enabled = enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean enabled() {
        return enabled;
    }

    public void log(String message) {
        if (enabled) {
            logger.info("[debug] " + message);
        }
    }
}
