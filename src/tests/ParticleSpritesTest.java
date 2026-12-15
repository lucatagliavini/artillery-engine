package tests;

import core.log.Log;
import core.log.LogLevel;
import effects.ParticleSprites;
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
        for (int y = N; y < 2 * N; y++) for (int x = N; x < 2 * N; x++) mSheet.setPixel(x, y, 0xFFFF8000);
        Texture[] mOpaque = ParticleSprites.fromSheet(mSheet, null, 1.0), mLight = ParticleSprites.fromSheet(mSheet, null, 0.0);
        LogTest.assertEquals(9, mOpaque.length, "nove varianti");
        LogTest.assertEquals(0xFFFF8000, mOpaque[4].getPixel(N / 2, N / 2), "opaco");
        LogTest.assertEquals(0x00FF8000, mLight[4].getPixel(N / 2, N / 2), "luce additiva");
        for (int c : mOpaque[0].getPixels()) LogTest.assertEquals(0, c, "il nero diventa trasparente");
    }

    private static void testTint() {
        int c = ParticleSprites.fromSheet(filled(3 * N, 0xFF808080), 0x201818, 1.0)[0].getPixel(N / 2, N / 2);
        LogTest.assertEquals(128, channel(c, 24), "alpha = luminosita'");
        int[] mTint = {0x20, 0x18, 0x18};
        for (int i = 0; i < 3; i++) {
            TerrainCollisionTest.near(mTint[i] * 128 / 255.0, channel(c, 16 - 8 * i), 1, "canale " + i);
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
            Texture[] mSprites = ParticleSprites.fromSheet(mBad, 0x1A1818, 1.0);
            LogTest.assertEquals(9, mSprites.length, "nove varianti di riserva");
            for (Texture t : mSprites) LogTest.assertTrue(t != null && channel(t.getPixel(N / 2, N / 2), 24) > 240, "sfumatura di riserva");
        }
    }

    private static void testRealSheets() {
        for (String mName : new String[]{"fire", "smoke"}) {
            Texture[] mSprites = ParticleSprites.fromSheet(TextureLoader.loadTexture("particles/" + mName + ".png"), null, 1.0);
            for (int k = 0; k < 9; k++) {
                Texture t = mSprites[k];
                for (int i = 0; i < N; i++) {
                    int nEdge = Math.max(Math.max(channel(t.getPixel(i, 0), 24), channel(t.getPixel(i, N - 1), 24)),
                            Math.max(channel(t.getPixel(0, i), 24), channel(t.getPixel(N - 1, i), 24)));
                    LogTest.assertTrue(nEdge <= 8, mName + " " + k + ": bordo visibile, alpha " + nEdge);
                }
                LogTest.assertTrue(channel(t.getPixel(N / 2, N / 2), 24) > 100, mName + " " + k + ": centro troppo debole");
            }
        }
    }
}
