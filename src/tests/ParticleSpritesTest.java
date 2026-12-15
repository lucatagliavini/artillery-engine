package tests;

import core.log.Log;
import core.log.LogLevel;
import effects.ParticleSprites;
import effects.ParticleSystem;
import graphics.Texture;
import resources.TextureLoader;

import java.util.Map;

/** Test headless degli sprite premoltiplicati di fuoco e fumo. */
public class ParticleSpritesTest {

    private static final int N = ParticleSprites.SIZE;

    public static void runAllTests() {
        Log.configure(LogLevel.OFF, Map.of(), null);
        testLuminanceToAlpha();
        testTint();
        testHeatRamp();
        testEverySpriteLoads();
        testUprightSpritesShareBase();
        testRadial();
        testBadSheetFallsBack();
        testRealSheets();
        Log.configure(LogLevel.INFO, Map.of(), null);
        System.out.println("TUTTI I TEST PARTICLESPRITES PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static Texture filled(int nSize, int argb) {
        Texture t = new Texture(nSize, nSize);
        t.clear(argb);
        return t;
    }

    private static int channel(int c, int nShift) {
        return (c >>> nShift) & 0xFF;
    }

    private static void testLuminanceToAlpha() {
        Texture mSheet = filled(3 * N, 0xFF000000);
        for (int y = N; y < 2 * N; y++) for (int x = N; x < 2 * N; x++) mSheet.setPixel(x, y, 0xFFFFFFFF);
        Texture[] mOpaque = ParticleSprites.fromSheet(mSheet, 0, 0xFF8000, 1.0), mLight = ParticleSprites.fromSheet(mSheet, 0, 0xFF8000, 0.0);
        LogTest.assertEquals(9, mOpaque.length, "nove varianti");
        LogTest.assertEquals(0xFFFF8000, mOpaque[4].getPixel(N / 2, N / 2), "opaco");
        LogTest.assertEquals(0x00FF8000, mLight[4].getPixel(N / 2, N / 2), "luce additiva");
        for (int c : mOpaque[0].getPixels()) LogTest.assertEquals(0, c, "il nero diventa trasparente");
    }

    private static void testTint() {
        int c = ParticleSprites.fromSheet(filled(3 * N, 0xFF808080), 0x201818, 0x201818, 1.0)[0].getPixel(N / 2, N / 2);
        LogTest.assertEquals(128, channel(c, 24), "alpha = luminosita'");
        int[] mTint = {0x20, 0x18, 0x18};
        for (int i = 0; i < 3; i++) {
            TerrainCollisionTest.near(mTint[i] * 128 / 255.0, channel(c, 16 - 8 * i), 1, "canale " + i);
        }
    }

    /** Le parti rosse del foglio diventano ambra poco luminosa, quelle chiare giallo: nessun rosso residuo. */
    private static void testHeatRamp() {
        int nRed = ParticleSprites.fromSheet(filled(3 * N, 0xFFC80000), 0xFFB000, 0xFFF0A0, 0.0)[0].getPixel(N / 2, N / 2);
        int nYellow = ParticleSprites.fromSheet(filled(3 * N, 0xFFFFE040), 0xFFB000, 0xFFF0A0, 0.0)[0].getPixel(N / 2, N / 2);
        LogTest.assertTrue(channel(nRed, 8) > 0.6 * channel(nRed, 16), "rosso -> ambra");
        LogTest.assertTrue(channel(nYellow, 16) > 2 * channel(nRed, 16), "il giallo e' piu' luminoso del rosso");
        LogTest.assertTrue(channel(nYellow, 8) > 0.85 * channel(nYellow, 16), "giallo pieno");
    }

    private static void testEverySpriteLoads() {
        for (ParticleSprites.Art a : ParticleSprites.Art.values()) {
            Texture[] mSprites = ParticleSprites.load(a, 0x806040);
            LogTest.assertEquals(ParticleSystem.VARIANTS, mSprites.length, a + ": una texture per variante");
            for (Texture t : mSprites) LogTest.assertTrue(t != null, a + ": texture presente");
        }
    }

    /** Fiammelle e fili di fumo poggiano tutti alla stessa quota, anche se nel foglio le basi sono sfalsate. */
    private static void testUprightSpritesShareBase() {
        for (ParticleSprites.Art a : new ParticleSprites.Art[]{ParticleSprites.Art.FLAME, ParticleSprites.Art.WISP}) {
            Texture[] mSprites = ParticleSprites.load(a, 0);
            for (int k = 0; k < mSprites.length; k++) {
                int nPeak = 0, nBase = 0;
                for (int c : mSprites[k].getPixels()) nPeak = Math.max(nPeak, channel(c, 24));
                for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) {
                    if (channel(mSprites[k].getPixel(x, y), 24) * 4 >= nPeak) nBase = y;
                }
                TerrainCollisionTest.near(ParticleSprites.BASE * N, nBase + 1, 1, a + " " + k + ": base");
            }
        }
    }

    private static void testRadial() {
        Texture t = ParticleSprites.radial(0xFFFFB040, 1.0);
        LogTest.assertTrue(channel(t.getPixel(N / 2, N / 2), 24) > 240, "centro pieno");
        LogTest.assertEquals(0, t.getPixel(0, 0), "angolo vuoto");
        LogTest.assertEquals(0, t.getPixel(N - 1, N - 1), "angolo opposto vuoto");
        for (int c : t.getPixels()) {
            int a = channel(c, 24);
            LogTest.assertTrue(channel(c, 16) <= a && channel(c, 8) <= a && channel(c, 0) <= a, "premoltiplicato valido");
        }
    }

    private static void testBadSheetFallsBack() {
        for (Texture mBad : new Texture[]{null, filled(9, 0xFFFFFFFF)}) {
            Texture[] mSprites = ParticleSprites.fromSheet(mBad, 0x1A1818, 0x1A1818, 1.0);
            LogTest.assertEquals(9, mSprites.length, "nove varianti di riserva");
            for (Texture t : mSprites) LogTest.assertTrue(t != null && channel(t.getPixel(N / 2, N / 2), 24) > 240, "sfumatura di riserva");
        }
    }

    private static void testRealSheets() {
        for (String mName : new String[]{"fire", "smoke", "smoke_haze", "smoke_wisp", "flame"}) {
            Texture[] mSprites = ParticleSprites.fromSheet(TextureLoader.loadTexture("particles/" + mName + ".png"), 0xFFFFFF, 0xFFFFFF, 1.0);
            for (int k = 0; k < 9; k++) {
                Texture t = mSprites[k];
                for (int i = 0; i < N; i++) {
                    int nEdge = Math.max(Math.max(channel(t.getPixel(i, 0), 24), channel(t.getPixel(i, N - 1), 24)),
                            Math.max(channel(t.getPixel(0, i), 24), channel(t.getPixel(N - 1, i), 24)));
                    LogTest.assertTrue(nEdge <= 8, mName + " " + k + ": bordo visibile, alpha " + nEdge);
                }
                int nPeak = 0;
                for (int y = N / 3; y < N * 2 / 3; y++) for (int x = N / 3; x < N * 2 / 3; x++) nPeak = Math.max(nPeak, channel(t.getPixel(x, y), 24));
                LogTest.assertTrue(nPeak > 100, mName + " " + k + ": centro troppo debole");
            }
        }
    }
}
