package core.config;

import core.log.LogCategory;
import core.log.LogLevel;

import java.util.Map;

/** Impostazioni globali lette da game.properties (immutabili). */
public record GameSettings(
        String windowTitle,
        int virtualWidth,
        int virtualHeight,
        int windowWidth,
        int windowHeight,
        boolean windowResizable,
        boolean windowFullscreen,
        double ups,
        boolean debug,
        boolean debugOverlay,
        LogLevel logLevel,
        Map<LogCategory, LogLevel> logLevelOverrides,
        boolean logToFile
) {
    public GameSettings {
        logLevelOverrides = Map.copyOf(logLevelOverrides);
    }
}
