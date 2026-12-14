package tests;

import core.config.ConfigLoader;
import core.config.WaterSettings;
import core.log.Log;
import core.log.LogLevel;
import water.WaterSurface;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/** Test headless della superficie d'acqua a molle. */
public class WaterSurfaceTest {

    private static final double DT = 1.0 / 120.0;

    public static void runAllTests() throws Exception {
        testRestStaysAtRest();
        testWaveDecays();
        testSymmetricPropagation();
        testHugeImpulseFinite();
        testUnstableWaveSpeedClamped();
        testStableWithHighDampingAndLowUps();
        testWindChangesAmbient();
        testUnderwater();
        System.out.println("TUTTI I TEST WATERSURFACE PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    /** Impostazioni dai default, con righe di override opzionali. */
    static WaterSettings settings(String mOverrides) throws Exception {
        Path mDir = Files.createTempDirectory("water");
        Files.writeString(mDir.resolve("map.properties"), mOverrides);
        Log.configure(LogLevel.ERROR, Map.of(), null);
        WaterSettings s = WaterSettings.from(ConfigLoader.load(mDir.resolve("map.properties")));
        Log.configure(LogLevel.INFO, Map.of(), null);
        return s;
    }

    private static WaterSurface surface() throws Exception {
        return new WaterSurface(1280, 500, settings(""), DT);
    }

    private static void testRestStaysAtRest() throws Exception {
        WaterSurface w = surface();
        for (int i = 0; i < 600; i++) w.step(DT);
        for (int x = 0; x <= 1280; x += 7) LogTest.assertTrue(w.springOffset(x) == 0.0, "a riposo a x=" + x);
        LogTest.assertTrue(w.energy() == 0.0, "energia nulla");
    }

    private static void testWaveDecays() throws Exception {
        WaterSurface w = surface();
        w.impulse(640, 400, 30);
        w.step(DT);
        double fE0 = w.energy();
        LogTest.assertTrue(fE0 > 0, "energia iniziale positiva");
        for (int i = 0; i < 1200; i++) w.step(DT);
        LogTest.assertTrue(w.energy() < 0.01 * fE0, "energia dopo 10 s: " + w.energy() + " su " + fE0);
    }

    private static void testSymmetricPropagation() throws Exception {
        WaterSurface w = surface();
        double fDx = w.columnSpacing();
        double fX0 = 160 * fDx;
        w.impulse(fX0, 300, 25);
        for (int i = 0; i < 120; i++) w.step(DT);
        for (int k = 1; k <= 20; k++) {
            MathUtilsTest.assertNear(w.springOffset(fX0 - k * fDx), w.springOffset(fX0 + k * fDx), 1e-9, "simmetria k=" + k);
        }
        LogTest.assertTrue(w.springOffset(fX0 + 40 * fDx) != 0.0, "l'onda si e' propagata");
    }

    private static void testHugeImpulseFinite() throws Exception {
        WaterSurface w = surface();
        w.impulse(640, 1e12, 50);
        w.impulse(640, Double.NaN, 50);
        w.impulse(Double.NaN, 100, 50);
        for (int i = 0; i < 600; i++) w.step(DT);
        double fMax = w.settings().maxDisplacement();
        for (int x = 0; x <= 1280; x++) {
            double fH = w.springOffset(x);
            LogTest.assertTrue(Double.isFinite(fH) && Math.abs(fH) <= fMax, "valore finito e limitato a x=" + x);
        }
        LogTest.assertTrue(Double.isFinite(w.energy()), "energia finita");
    }

    private static void testUnstableWaveSpeedClamped() throws Exception {
        Path mLogDir = Files.createTempDirectory("waterlog");
        WaterSettings s = settings("water.waveSpeed=5000\n");
        Log.configure(LogLevel.INFO, Map.of(), mLogDir);
        WaterSurface w = new WaterSurface(1280, 500, s, DT);
        Log.configure(LogLevel.INFO, Map.of(), null);
        w.impulse(640, 400, 30);
        for (int i = 0; i < 600; i++) w.step(DT);
        for (int x = 0; x <= 1280; x += 3) LogTest.assertTrue(Double.isFinite(w.springOffset(x)), "nessun NaN");
        String mLog = Files.readString(mLogDir.resolve("engine.log"));
        LogTest.assertTrue(mLog.contains("[WARN ] [WATER  ]"), "WARN di stabilita' nel log");
    }

    private static void testWindChangesAmbient() throws Exception {
        WaterSurface w = surface();
        for (int i = 0; i < 60; i++) w.step(DT);
        double fCalm = w.ambientOffset(300);
        double fMaxCalm = maxAmbient(w);
        w.setWind(1.0);
        LogTest.assertTrue(w.ambientOffset(300) != fCalm, "il vento cambia le onde");
        MathUtilsTest.assertNear(maxAmbient(w) / fMaxCalm, 2.5, 0.25, "ampiezza col vento");
    }

    private static double maxAmbient(WaterSurface w) {
        double fMax = 0;
        for (int x = 0; x < 1000; x++) fMax = Math.max(fMax, Math.abs(w.ambientOffset(x)));
        return fMax;
    }

    private static void testUnderwater() throws Exception {
        WaterSurface w = surface();
        LogTest.assertTrue(w.isUnderwater(100, 900), "sott'acqua");
        LogTest.assertTrue(!w.isUnderwater(100, 100), "fuori dall'acqua");
    }

    /**
     * Con parametri validi ma estremi (smorzamento alto, passo lungo) l'onda deve comunque
     * spegnersi: l'energia finale deve essere molto minore di quella iniziale.
     */
    private static void testStableWithHighDampingAndLowUps() throws Exception {
        assertDecays(settings("water.damping=50\nwater.waveSpeed=5000\n"), DT, "damping 50, waveSpeed 5000, 120 UPS");
        assertDecays(settings(""), 1.0 / 30.0, "default a 30 UPS");
        assertDecays(settings("water.stiffness=500\nwater.damping=50\n"), 1.0 / 30.0, "k 500, damping 50 a 30 UPS");
    }

    private static void assertDecays(WaterSettings s, double fDt, String mCase) {
        WaterSurface w = new WaterSurface(1280, 500, s, fDt);
        w.impulse(640, 300, 30);
        w.step(fDt);
        double fE0 = w.energy();
        for (int i = 0; i < 3000; i++) w.step(fDt);
        LogTest.assertTrue(w.energy() < 0.01 * fE0, mCase + ": energia " + w.energy() + " su iniziale " + fE0);
    }
}
