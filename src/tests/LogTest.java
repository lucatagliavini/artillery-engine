package tests;

import core.log.Log;
import core.log.LogCategory;
import core.log.LogLevel;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Map;

/** Test headless del logger: formato, filtri per livello/categoria, file e rotazione. */
public class LogTest {

    public static void runAllTests() throws Exception {
        testFormatLine();
        testLevelFiltering();
        testFileAndRotation();
        testUnwritableDir();
        // Ripristino: solo console, INFO.
        Log.configure(LogLevel.INFO, Map.of(), null);
        System.out.println("TUTTI I TEST LOG PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    private static void testFormatLine() {
        String mLine = Log.formatLine(LocalDateTime.of(2026, 12, 14, 10, 15, 2, 113_000_000),
                LogLevel.INFO, LogCategory.MATCH, 12.35, "Turno 3");
        assertEquals("2026-12-14T10:15:02.113 [INFO ] [MATCH  ] t=12.350s Turno 3", mLine, "formatLine");
    }

    private static void testLevelFiltering() {
        Log.configure(LogLevel.INFO, Map.of(LogCategory.PHYSICS, LogLevel.TRACE), null);
        assertTrue(!Log.isEnabled(LogCategory.MATCH, LogLevel.DEBUG), "MATCH DEBUG disabilitato");
        assertTrue(Log.isEnabled(LogCategory.MATCH, LogLevel.WARN), "MATCH WARN abilitato");
        assertTrue(Log.isEnabled(LogCategory.PHYSICS, LogLevel.TRACE), "PHYSICS TRACE abilitato (override)");
        Log.configure(LogLevel.OFF, Map.of(), null);
        assertTrue(!Log.isEnabled(LogCategory.CORE, LogLevel.ERROR), "OFF disabilita tutto");
    }

    private static void testFileAndRotation() throws Exception {
        Path mDir = Files.createTempDirectory("logtest");
        Log.resetForTests();
        Log.warn(LogCategory.CONFIG, "pre-configure");
        Log.configure(LogLevel.INFO, Map.of(), mDir);
        Log.info(LogCategory.CORE, "prima");
        Log.shutdown();
        Log.configure(LogLevel.INFO, Map.of(), mDir);
        Log.info(LogCategory.CORE, "seconda");
        Log.shutdown();
        String mPrev = Files.readString(mDir.resolve("engine.prev.log"));
        String mCurr = Files.readString(mDir.resolve("engine.log"));
        assertTrue(mPrev.contains("pre-configure"), "prev contiene riga bufferizzata pre-configure");
        assertTrue(mPrev.contains("prima"), "prev contiene 'prima'");
        assertTrue(mCurr.contains("seconda"), "log corrente contiene 'seconda'");
        assertTrue(!mCurr.contains("prima"), "log corrente non contiene 'prima'");
    }

    private static void testUnwritableDir() throws Exception {
        Path mFile = Files.createTempFile("logtest", ".txt");
        Log.configure(LogLevel.INFO, Map.of(), mFile); // la "cartella" e' un file: deve degradare
        Log.info(LogCategory.CORE, "dopo configure fallito");
        Log.shutdown();
    }

    static void assertTrue(boolean bCondition, String mWhat) {
        if (!bCondition) throw new AssertionError("Fallito: " + mWhat);
    }

    static void assertEquals(Object mExpected, Object mActual, String mWhat) {
        if (!mExpected.equals(mActual)) {
            throw new AssertionError(mWhat + ": atteso <" + mExpected + ">, ottenuto <" + mActual + ">");
        }
    }
}
