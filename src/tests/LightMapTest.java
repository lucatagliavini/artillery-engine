package tests;

import effects.LightMap;

/** Test headless della mappa di buio e luci (1280x720 -> 320x180, 1 texel = 4 px virtuali). */
public class LightMapTest {

    private static final int DARK = 0x80000000;
    private static final int FULLY_LIT = 0x00281808;
    /** Centro del texel (100, 50). */
    private static final double X = 402.0, Y = 202.0;

    public static void runAllTests() {
        testUniformDarkness();
        testLightCenter();
        testOverlapIsBounded();
        testFullDark();
        testGlowBelow();
        testClearRemovesOldLight();
        testInvalidAndOffscreenLights();
        testCoversOtherAspectRatios();
        System.out.println("TUTTI I TEST LIGHTMAP PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static LightMap map(double fAmbient) {
        LightMap l = new LightMap(1280, 720, fAmbient);
        l.clear();
        return l;
    }

    static int alpha(LightMap l, int x, int y) {
        return l.texture().getPixel(x, y) >>> 24;
    }

    private static void assertPixel(int iExpected, LightMap l, int x, int y, String mMessage) {
        LogTest.assertEquals(Integer.toHexString(iExpected), Integer.toHexString(l.texture().getPixel(x, y)), mMessage);
    }

    static void assertUniform(LightMap l, String mMessage) {
        for (int y = 0; y < l.texture().getHeight(); y++) {
            for (int x = 0; x < l.texture().getWidth(); x++) assertPixel(DARK, l, x, y, mMessage);
        }
    }

    private static void testUniformDarkness() {
        LightMap l = map(0.5);
        l.bake();
        assertUniform(l, "senza luci: buio uniforme");
    }

    private static void testLightCenter() {
        LightMap l = map(0.5);
        l.addLight(X, Y, 40, 1);
        l.bake();
        assertPixel(FULLY_LIT, l, 100, 50, "centro della luce");
        LogTest.assertEquals(0x38, alpha(l, 105, 50), "meta' raggio");
        assertPixel(DARK, l, 111, 50, "oltre il raggio");
    }

    private static void testOverlapIsBounded() {
        LightMap l = map(0.5);
        for (int i = 0; i < 10; i++) l.addLight(X, Y, 40, 1);
        l.bake();
        assertPixel(FULLY_LIT, l, 100, 50, "luci sovrapposte: stesso massimo");
    }

    private static void testFullDark() {
        LightMap l = map(0.0);
        l.addLight(X, Y, 40, 1);
        l.bake();
        assertPixel(0x00503010, l, 100, 50, "buio totale: centro illuminato");
        assertPixel(0xFF000000, l, 0, 0, "buio totale: nero lontano");
    }

    private static void testGlowBelow() {
        LightMap l = map(0.5);
        l.addGlowBelow(x -> 400, 160);
        l.bake();
        assertPixel(FULLY_LIT, l, 10, 100, "sotto la superficie");
        assertPixel(FULLY_LIT, l, 10, 179, "fondo");
        assertPixel(DARK, l, 10, 59, "oltre la portata");
        LogTest.assertTrue(alpha(l, 10, 99) < alpha(l, 10, 79), "piu' luce vicino alla superficie");
        LogTest.assertTrue(alpha(l, 10, 79) < 0x80, "luce entro la portata");
    }

    private static void testClearRemovesOldLight() {
        LightMap l = map(0.5);
        l.addLight(X, Y, 40, 1);
        l.bake();
        l.clear();
        l.bake();
        assertUniform(l, "nessun residuo dopo clear");
    }

    private static void testInvalidAndOffscreenLights() {
        LightMap l = map(0.5);
        l.addLight(Double.NaN, Y, 40, 1);
        l.addLight(X, Y, Double.NaN, 1);
        l.addLight(X, Y, 0, 1);
        l.addLight(X, Y, -5, 1);
        l.addLight(X, Y, 40, Double.NaN);
        l.addGlowBelow(x -> Double.NaN, 160);
        l.bake();
        assertUniform(l, "sorgenti non valide ignorate");

        l.addLight(-20, Y, 100, 1);
        l.bake();
        LogTest.assertTrue(alpha(l, 0, 50) < 0x80, "luce fuori schermo rischiara il bordo");

        l.clear();
        l.addLight(X, Y, 1e9, 1);
        l.bake();
        LogTest.assertEquals(0, alpha(l, 0, 0), "luce enorme copre tutto");
    }

    private static void testCoversOtherAspectRatios() {
        int[][] mSizes = {{1024, 768}, {1920, 1080}, {320, 180}, {1280, 1024}, {7680, 4320}};
        for (int[] s : mSizes) {
            LightMap l = new LightMap(s[0], s[1], 0.5);
            String mSize = s[0] + "x" + s[1];
            LogTest.assertTrue(l.texture().getWidth() <= 320 && l.texture().getHeight() <= 180, mSize + ": texture piccola");
            LogTest.assertTrue(l.drawWidth() >= s[0] - 0.01 && l.drawHeight() >= s[1] - 0.01, mSize + ": area coperta");
        }
        LogTest.assertEquals(240, new LightMap(1024, 768, 0.5).texture().getWidth(), "1024x768: larghezza");
        LogTest.assertEquals(180, new LightMap(1024, 768, 0.5).texture().getHeight(), "1024x768: altezza");
        LogTest.assertEquals(320, new LightMap(1920, 1080, 0.5).texture().getWidth(), "1920x1080: larghezza");
        LogTest.assertEquals(180, new LightMap(1920, 1080, 0.5).texture().getHeight(), "1920x1080: altezza");
    }
}
