package tests;

import core.Settings;
import core.config.ConfigLoader;
import core.config.GameSettings;
import core.log.Log;
import core.log.LogCategory;
import core.log.LogLevel;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/** Test headless della configurazione: default, lettura, valori invalidi, valori effettivi. */
public class ConfigTest {

    public static void runAllTests() throws Exception {
        Log.configure(LogLevel.INFO, Map.of(), null);
        testDefaultsWhenFileMissing();
        testValuesFromFile();
        testInvalidValues();
        testEffectiveValues();
        testGetBeforeLoad();
        Log.configure(LogLevel.INFO, Map.of(), null);
        System.out.println("TUTTI I TEST CONFIG PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    private static void testDefaultsWhenFileMissing() throws Exception {
        Path mDir = Files.createTempDirectory("cfgtest");
        GameSettings mSettings = Settings.load(mDir, null);
        LogTest.assertEquals(1280, mSettings.virtualWidth(), "virtualWidth default");
        LogTest.assertEquals(120.0, mSettings.ups(), "ups default");
        LogTest.assertEquals(LogLevel.INFO, mSettings.logLevel(), "logLevel default");
        LogTest.assertEquals(true, mSettings.windowResizable(), "windowResizable default");
    }

    private static void testValuesFromFile() throws Exception {
        Path mDir = writeConfig("""
                render.virtualWidth=1920
                window.fullscreen=TRUE
                log.level=debug
                log.level.PHYSICS=TRACE
                """);
        GameSettings mSettings = Settings.load(mDir, null);
        LogTest.assertEquals(1920, mSettings.virtualWidth(), "virtualWidth letto");
        LogTest.assertEquals(true, mSettings.windowFullscreen(), "fullscreen letto");
        LogTest.assertEquals(LogLevel.DEBUG, mSettings.logLevel(), "logLevel letto");
        LogTest.assertEquals(LogLevel.TRACE, mSettings.logLevelOverrides().get(LogCategory.PHYSICS), "override PHYSICS");
    }

    private static void testInvalidValues() throws Exception {
        Path mDir = writeConfig("""
                render.virtualWidth=0
                loop.ups=abc
                window.resizable=forse
                log.level=LOUD
                """);
        GameSettings mSettings = Settings.load(mDir, null);
        LogTest.assertEquals(1280, mSettings.virtualWidth(), "virtualWidth fuori range -> default");
        LogTest.assertEquals(120.0, mSettings.ups(), "ups non numerico -> default");
        LogTest.assertEquals(true, mSettings.windowResizable(), "boolean invalido -> default");
        LogTest.assertEquals(LogLevel.INFO, mSettings.logLevel(), "enum invalido -> default");
    }

    private static void testEffectiveValues() throws Exception {
        Path mDir = writeConfig("loop.ups=60\n");
        ConfigLoader mLoader = ConfigLoader.load(mDir.resolve("game.properties"));
        mLoader.getInt("loop.ups", 120, 30, 1000);
        mLoader.getInt("render.virtualWidth", 1280, 320, 7680);
        Map<String, String> mValues = mLoader.effectiveValues();
        LogTest.assertEquals("60", mValues.get("loop.ups"), "effettivo loop.ups");
        LogTest.assertEquals("1280", mValues.get("render.virtualWidth"), "effettivo render.virtualWidth");
    }

    private static void testGetBeforeLoad() {
        Settings.resetForTests();
        try {
            Settings.get();
            throw new AssertionError("get() prima di load() deve lanciare IllegalStateException");
        } catch (IllegalStateException expected) {
            // ok
        }
    }

    private static Path writeConfig(String mContent) throws Exception {
        Path mDir = Files.createTempDirectory("cfgtest");
        Files.writeString(mDir.resolve("game.properties"), mContent);
        return mDir;
    }
}
