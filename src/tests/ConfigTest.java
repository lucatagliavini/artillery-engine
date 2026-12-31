package tests;

import core.Settings;
import core.config.ConfigLoader;
import core.config.ExplosionSettings;
import core.config.GameSettings;
import core.config.PhysicsSettings;
import core.config.TerrainMaterial;
import core.log.Log;
import core.log.LogCategory;
import core.log.LogLevel;

import game.match.MatchRules;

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
        testMapDefaults();
        testMapValues();
        testMapInvalid();
        testTerrainMaterial();
        testAmbientLight();
        testClimate();
        testWaterDefaults();
        testLiquidType();
        testPhysicsDefaults();
        testPhysicsInvalid();
        testExplosionDefaults();
        testWaterSinkDefaults();
        testTurnTime();
        testMatchRules();
        testLookAhead();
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

    private static void testMapDefaults() throws Exception {
        Path mDir = Files.createTempDirectory("cfgtest");
        Settings.load(mDir, null);
        LogTest.assertEquals(3.0, Settings.map().widthScreens(), "widthScreens default");
        LogTest.assertTrue(Settings.map().seed().isEmpty(), "seed default vuoto");
        LogTest.assertEquals(3840, Settings.map().mapWidth(1280), "larghezza mappa");
        LogTest.assertEquals(1080, Settings.map().mapHeight(720), "altezza mappa");
        LogTest.assertEquals(2.0, Settings.camera().zoomMax(), "zoomMax default");
        LogTest.assertEquals(1.0, Settings.map().ambientLight(), "luce ambiente default: giorno pieno");
        LogTest.assertEquals(0.0, Settings.water().lightReach(), "l'acqua non fa luce");
    }

    private static void testMapValues() throws Exception {
        Path mDir = writeMapConfig("map.seed=12345\nterrain.colorGrass=#80112233\nterrain.colorDirt=#445566\n");
        Settings.load(mDir, null);
        LogTest.assertEquals(12345L, Settings.map().seed().getAsLong(), "seed letto");
        LogTest.assertEquals(0x80112233, Settings.map().colorGrass().getAsInt(), "colore con alpha");
        LogTest.assertEquals(0xFF445566, Settings.map().colorDirt(), "colore senza alpha");
    }

    private static void testMapInvalid() throws Exception {
        Path mDir = writeMapConfig("map.seed=abc\nterrain.colorGrass=verde\nterrain.octaves=0\n");
        Settings.load(mDir, null);
        LogTest.assertTrue(Settings.map().seed().isEmpty(), "seed non valido -> vuoto");
        LogTest.assertTrue(Settings.map().colorGrass().isEmpty(), "colore non valido -> calcolato");
        LogTest.assertEquals(5, Settings.map().octaves(), "ottave non valide -> default");
    }

    private static void testTerrainMaterial() throws Exception {
        Settings.load(Files.createTempDirectory("cfgtest"), null);
        LogTest.assertEquals(TerrainMaterial.DIRT, Settings.map().material(), "materiale default");
        Settings.load(writeMapConfig("terrain.material=ice\nterrain.colorGrass=\n"), null);
        LogTest.assertEquals(TerrainMaterial.ICE, Settings.map().material(), "materiale letto");
        LogTest.assertTrue(Settings.map().colorGrass().isEmpty(), "bordo vuoto -> calcolato");
        LogTest.assertEquals("05_ice.png", Settings.map().background(), "sfondo del tema");
        Settings.load(writeMapConfig("map.background=none\n"), null);
        LogTest.assertEquals("", Settings.map().background(), "nessuno sfondo");
        Settings.load(writeMapConfig("map.background=mio.png\n"), null);
        LogTest.assertEquals("mio.png", Settings.map().background(), "sfondo esplicito");
        Settings.load(writeMapConfig("terrain.material=ice\nterrain.colorGrass=#112233\n"), null);
        LogTest.assertEquals(0xFF112233, Settings.map().colorGrass().getAsInt(), "bordo esplicito vince sul tema");
        Settings.load(writeMapConfig("terrain.material=formaggio\n"), null);
        LogTest.assertEquals(TerrainMaterial.DIRT, Settings.map().material(), "materiale non valido -> default");
    }

    private static void testAmbientLight() throws Exception {
        Settings.load(writeMapConfig("light.ambient=0.3\n"), null);
        LogTest.assertEquals(0.3, Settings.map().ambientLight(), "luce ambiente letta");
        Settings.load(writeMapConfig("light.ambient=2\n"), null);
        LogTest.assertEquals(1.0, Settings.map().ambientLight(), "luce ambiente fuori range -> default");
        Settings.load(writeMapConfig("light.ambient=buio\n"), null);
        LogTest.assertEquals(1.0, Settings.map().ambientLight(), "luce ambiente non numerica -> default");
        Settings.load(writeMapConfig("water.type=lava\nwater.lightReach=0\n"), null);
        LogTest.assertEquals(0.0, Settings.water().lightReach(), "portata esplicita vince sul tipo");
    }

    private static Path writeMapConfig(String mContent) throws Exception {
        Path mDir = Files.createTempDirectory("cfgtest");
        Files.writeString(mDir.resolve("map.properties"), mContent);
        return mDir;
    }

    private static void testPhysicsDefaults() throws Exception {
        Settings.load(Files.createTempDirectory("cfgtest"), null);
        PhysicsSettings mExpected = new PhysicsSettings(900.0, 9, 256, 12.0, 30, 30.0, 0.6, 60.0, 20);
        LogTest.assertEquals(mExpected, Settings.physics(), "fisica: default da file vuoto");
        LogTest.assertEquals(mExpected, PhysicsSettings.defaults(), "fisica: defaults()");
    }

    private static void testPhysicsInvalid() throws Exception {
        Settings.load(writeConfig("physics.rayCount=2\nphysics.gravity=abc\nphysics.sleepSteps=10\n"), null);
        LogTest.assertEquals(9, Settings.physics().rayCount(), "rayCount fuori range -> default");
        LogTest.assertEquals(900.0, Settings.physics().gravity(), "gravity non numerica -> default");
        LogTest.assertEquals(10, Settings.physics().sleepSteps(), "sleepSteps letto");
    }

    private static void testExplosionDefaults() throws Exception {
        Settings.load(Files.createTempDirectory("cfgtest"), null);
        ExplosionSettings mExpected = new ExplosionSettings(2800.0, 2.5, 0.35, 1500.0, 14, 12.0, 0.05, 2, 5.0);
        LogTest.assertEquals(mExpected, Settings.explosion(), "esplosioni: default da file vuoto");
        LogTest.assertEquals(mExpected, ExplosionSettings.defaults(), "esplosioni: defaults()");
    }

    private static void testWaterSinkDefaults() throws Exception {
        Settings.load(Files.createTempDirectory("cfgtest"), null);
        LogTest.assertEquals(3.0, Settings.water().sinkTime(), "sinkTime default");
        LogTest.assertEquals(4.0, Settings.water().drag(), "drag default");
        LogTest.assertEquals(0.7, Settings.water().buoyancy(), "buoyancy default");
        LogTest.assertEquals(6.0, Settings.water().sinkBubblesPerSecond(), "sinkBubblesPerSecond default");
    }

    private static void testTurnTime() throws Exception {
        Settings.load(Files.createTempDirectory("cfgtest"), null);
        LogTest.assertEquals(30.0, Settings.match().turnTime(), "default");
        Settings.load(writeConfig("turn.time=45\n"), null);
        LogTest.assertEquals(45.0, Settings.match().turnTime(), "dal file");
        Settings.load(writeConfig("turn.time=0\n"), null);
        LogTest.assertEquals(30.0, Settings.match().turnTime(), "non valido: default");
    }

    private static void testMatchRules() throws Exception {
        Settings.load(Files.createTempDirectory("cfgtest"), null);
        LogTest.assertEquals(MatchRules.defaults(), Settings.match(), "default");
        LogTest.assertEquals(new MatchRules(30, 1.5, 1, true, true, true), Settings.match(), "valori");
        Settings.load(writeConfig("turn.deathPause=0\nwind.max=0.4\nmatch.intro=false\n"), null);
        LogTest.assertEquals(new MatchRules(30, 0, 0.4, false, true, true), Settings.match(), "dal file");
        Settings.load(writeConfig("turn.deathPause=11\nwind.max=1.1\n"), null);
        LogTest.assertEquals(MatchRules.defaults(), Settings.match(), "non validi: default");
        LogTest.assertEquals(new MatchRules(30, 1.5, 1, false, false, false), Settings.match().forScript(), "con uno script");
    }

    private static void testLookAhead() throws Exception {
        Settings.load(Files.createTempDirectory("cfgtest"), null);
        LogTest.assertEquals(2.5, Settings.camera().lookAhead(), "default");
        Settings.load(writeConfig("camera.lookAhead=4\n"), null);
        LogTest.assertEquals(4.0, Settings.camera().lookAhead(), "dal file");
        Settings.load(writeConfig("camera.lookAhead=9\n"), null);
        LogTest.assertEquals(2.5, Settings.camera().lookAhead(), "non valido: default");
    }

    private static void testLiquidType() throws Exception {
        Settings.load(writeMapConfig("""
                water.type=lava
                water.colorTop=
                water.colorDrop=#FF010203
                water.bubbleMinRadius=8
                water.bubbleMaxRadius=2
                """), null);
        LogTest.assertEquals(0xF2FF8A1E, Settings.water().colorTop(), "chiave vuota -> valore del tipo");
        LogTest.assertEquals(0xFF010203, Settings.water().colorDrop(), "chiave esplicita vince");
        LogTest.assertEquals(true, Settings.water().bubblesOnTop(), "lava: bolle sopra");
        LogTest.assertEquals(2.0, Settings.water().bubbleMinRadius(), "raggi invertiti: minimo");
        LogTest.assertEquals(8.0, Settings.water().bubbleMaxRadius(), "raggi invertiti: massimo");
        LogTest.assertEquals(160.0, Settings.water().lightReach(), "lava: portata della luce");
        LogTest.assertEquals(true, Settings.water().bubbleFlames(), "lava: fiammelle");
        LogTest.assertEquals(8.0, Settings.water().damping(), "lava: onde smorzate");
        LogTest.assertEquals(90.0, Settings.water().waveSpeed(), "lava: onde lente");
        LogTest.assertEquals(0.3, Settings.water().ambientSpeed(), "lava: sottofondo lento");
        Settings.load(writeMapConfig("water.type=birra\n"), null);
        LogTest.assertEquals(0xB846AADC, Settings.water().colorTop(), "tipo non valido -> WATER");
        LogTest.assertEquals(false, Settings.water().bubbleFlames(), "acqua: niente fiammelle");
        LogTest.assertEquals(1.6, Settings.water().damping(), "acqua: smorzamento");
        LogTest.assertEquals(220.0, Settings.water().waveSpeed(), "acqua: velocita' delle onde");
        LogTest.assertEquals(1.0, Settings.water().ambientSpeed(), "acqua: sottofondo");
    }

    /** Clima: vuoto = quello del tema, none = spento. */
    private static void testClimate() throws Exception {
        Settings.load(writeMapConfig("terrain.material=ice\nclimate=\n"), null);
        LogTest.assertEquals("neve", Settings.map().climate(), "clima del tema");
        LogTest.assertEquals("neve", Settings.climate().id(), "clima caricato");
        Settings.load(writeMapConfig("terrain.material=ice\nclimate=none\n"), null);
        LogTest.assertEquals("", Settings.map().climate(), "spento");
        Settings.load(writeMapConfig("terrain.material=plain\nclimate=\n"), null);
        LogTest.assertEquals("", Settings.map().climate(), "PLAIN non ha clima");
        Settings.load(writeMapConfig("climate=sabbia\nclimate.intensity=9\n"), null);
        LogTest.assertEquals("sabbia", Settings.map().climate(), "clima esplicito");
        LogTest.assertEquals(1.0, Settings.map().climateIntensity(), "intensita' non valida -> default");
    }

    private static void testWaterDefaults() throws Exception {
        Settings.load(Files.createTempDirectory("cfgtest"), null);
        LogTest.assertEquals(140.0, Settings.water().level(), "livello acqua default");
        LogTest.assertEquals(2000, Settings.water().particlesMax(), "particelle massime default");
    }
}
