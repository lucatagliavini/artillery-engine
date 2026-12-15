package tests;

import effects.LightMap;
import effects.LightSources;
import effects.ParticleSystem;
import effects.ParticleSystem.Kind;
import graphics.renderer2d.Camera2D;
import terrain.TerrainMask;
import water.WaterSurface;

/** Test headless delle sorgenti di luce. Vista 1280x720, camera in (640, 360): a zoom 1 mondo = schermo. */
public class LightSourcesTest {

    private static final double DT = 1.0 / 120.0;

    public static void runAllTests() throws Exception {
        testGlowLights();
        testFollowsCamera();
        testFades();
        testSparkLights();
        testFireKindsLight();
        testDarkKinds();
        testLavaGlows();
        System.out.println("TUTTI I TEST LIGHTSOURCES PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    private static WaterSurface water(double fRestY, String mOverrides) throws Exception {
        return new WaterSurface(1280, fRestY, WaterSurfaceTest.settings("water.ambientBubblesPerSecond=0\n" + mOverrides), DT);
    }

    private static ParticleSystem one(Kind k, double fLife) {
        ParticleSystem p = new ParticleSystem(10, 1);
        p.emitEffect(k, 640, 360, 0, 0, 40, fLife);
        return p;
    }

    private static LightMap light(ParticleSystem p, WaterSurface w, Camera2D c) {
        LightMap l = new LightMap(1280, 720, 0.5);
        LightSources.collect(l, p, w, c, 1280, 720);
        l.bake();
        return l;
    }

    private static int alpha(LightMap l, int x, int y) {
        return LightMapTest.alpha(l, x, y);
    }

    private static void testGlowLights() throws Exception {
        LightMap l = light(one(Kind.GLOW, 0.5), water(5000, ""), new Camera2D(640, 360, 1.0));
        LogTest.assertTrue(alpha(l, 160, 90) < 10, "alone: centro illuminato");
        LogTest.assertEquals(0x80, alpha(l, 185, 90), "alone: buio oltre 64 px");
    }

    private static void testFollowsCamera() throws Exception {
        WaterSurface w = water(5000, "");
        LightMap l = light(one(Kind.GLOW, 0.5), w, new Camera2D(640, 360, 2.0));
        LogTest.assertTrue(alpha(l, 185, 90) < 0x80, "zoom 2: raggio doppio");
        l = light(one(Kind.GLOW, 0.5), w, new Camera2D(740, 360, 1.0));
        LogTest.assertTrue(alpha(l, 135, 90) < 10, "camera spostata: la luce segue il mondo");
        LogTest.assertEquals(0x80, alpha(l, 160, 90), "camera spostata: buio al centro dello schermo");
    }

    private static void testFades() throws Exception {
        WaterSurface w = water(5000, "");
        Camera2D c = new Camera2D(640, 360, 1.0);
        ParticleSystem p = one(Kind.GLOW, 0.5);
        int nStart = alpha(light(p, w, c), 160, 90);
        for (int i = 0; i < 48; i++) p.step(DT, w, new TerrainMask(1280, 720), 900);
        LogTest.assertTrue(alpha(light(p, w, c), 160, 90) > nStart + 50, "la luce si spegne con la vita");
    }

    /** Una scintilla resta visibile anche lontano dall'esplosione, ma rischiara solo attorno a se'. */
    private static void testSparkLights() throws Exception {
        ParticleSystem p = new ParticleSystem(10, 1);
        p.emitEffect(Kind.SPARK, 642, 362, 0, 0, 2, 1.0);
        LightMap l = light(p, water(5000, ""), new Camera2D(640, 360, 1.0));
        LogTest.assertTrue(alpha(l, 160, 90) < 0x40, "scintilla: si vede nel buio");
        LogTest.assertEquals(0x80, alpha(l, 170, 90), "scintilla: buio a 40 px");
    }

    private static void testFireKindsLight() throws Exception {
        for (Kind k : new Kind[]{Kind.FLASH, Kind.FIRE, Kind.FLAME}) {
            LightMap l = light(one(k, 0.5), water(5000, ""), new Camera2D(640, 360, 1.0));
            LogTest.assertTrue(alpha(l, 160, 90) < 0x70, k + ": fa luce");
            LogTest.assertEquals(0x80, alpha(l, 10, 10), k + ": buio lontano");
        }
    }

    private static void testDarkKinds() throws Exception {
        ParticleSystem p = new ParticleSystem(10, 1);
        for (Kind k : new Kind[]{Kind.SMOKE, Kind.HAZE, Kind.WISP, Kind.DUST}) p.emitEffect(k, 640, 360, 0, 0, 40, 1.0);
        p.emit(Kind.DROP, 640, 360, 0, 0, 40);
        LightMapTest.assertUniform(light(p, water(5000, ""), new Camera2D(640, 360, 1.0)), "fumo e gocce non fanno luce");
    }

    private static void testLavaGlows() throws Exception {
        ParticleSystem p = new ParticleSystem(10, 1);
        Camera2D c = new Camera2D(640, 360, 1.0);
        LightMap l = light(p, water(500, "water.type=lava\nwater.ambientAmplitude=0\n"), c);
        LogTest.assertEquals(0, alpha(l, 10, 170), "dentro la lava: luce piena");
        LogTest.assertTrue(alpha(l, 10, 120) < 0x80, "poco sopra la lava: luce");
        LogTest.assertEquals(0x80, alpha(l, 10, 20), "lontano dalla lava: buio");
        LightMapTest.assertUniform(light(p, water(500, "water.type=water\nwater.ambientAmplitude=0\n"), c), "l'acqua non fa luce");
    }
}
