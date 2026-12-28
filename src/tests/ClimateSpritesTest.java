package tests;

import core.log.Log;
import core.log.LogLevel;
import core.debug.PngWriter;
import effects.climate.ClimateDef;
import effects.climate.ClimateDef.Element;
import effects.climate.ClimateSprites;
import graphics.Texture;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;

/** Test headless delle immagini dei climi: sfumature generate, fogli e ripiego. */
public class ClimateSpritesTest {

    private static final int N = ClimateSprites.SIZE;

    public static void runAllTests() throws Exception {
        try {
            Log.configure(LogLevel.OFF, Map.of(), null);
            testGeneratedSprite();
            testSheet();
            testShippedImagesLoad();
            testMissingImage();
        } finally {
            Log.configure(LogLevel.INFO, Map.of(), null);
        }
        System.out.println("TUTTI I TEST CLIMATESPRITES PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    private static Element element(String mImage, int iColor, boolean bGlow) {
        return new Element("x", mImage, iColor, 10, 20, 2, 3, 0, 100, 0, 0, 0, 1, bGlow);
    }

    /** Premoltiplicata: opaca = alpha pieno al centro, luminosa = alpha 0 e colore (luce additiva). */
    private static void testGeneratedSprite() {
        Texture t = ClimateSprites.load(Path.of("."), element("", 0xFFFF8040, false))[0];
        LogTest.assertEquals(N, t.getWidth(), "lato");
        LogTest.assertEquals(0xFFFF8040, t.getPixel(N / 2, N / 2), "centro pieno del colore richiesto");
        LogTest.assertEquals(0, t.getPixel(0, 0), "angolo vuoto");
        LogTest.assertTrue((t.getPixel(0, N / 2) >>> 24) < 40, "bordo morbido");
        LogTest.assertEquals(0x00FF8040, ClimateSprites.load(Path.of("."), element("", 0xFFFF8040, true))[0].getPixel(N / 2, N / 2), "luce additiva");
    }

    /** Foglio 3x3 su nero: nove varianti, il nero sparisce, il bianco prende il colore. */
    private static void testSheet() throws Exception {
        Path d = Files.createTempDirectory("clima-img");
        int n = 384;
        int[] p = new int[n * n];
        Arrays.fill(p, 0xFF000000);
        for (int y = 128; y < 256; y++) for (int x = 128; x < 256; x++) p[y * n + x] = 0xFFFFFFFF;
        PngWriter.write(d.resolve("f.png"), n, n, p);
        Texture[] t = ClimateSprites.load(d, element("f.png", 0xFF8FA23A, false));
        LogTest.assertEquals(9, t.length, "nove varianti");
        LogTest.assertEquals(0xFF8FA23A, t[4].getPixel(N / 2, N / 2), "bianco -> colore");
        LogTest.assertEquals(0, t[0].getPixel(N / 2, N / 2), "nero -> trasparente");
    }

    private static void testShippedImagesLoad() {
        for (String mId : ClimateDefTest.SHIPPED) {
            ClimateDef c = ClimateDef.load(ClimateDefTest.ROOT, mId);
            Map<Element, Texture[]> m = ClimateSprites.loadAll(ClimateDefTest.ROOT, c);
            for (Element e : c.elements()) LogTest.assertTrue(m.get(e) != null && m.get(e).length > 0, mId + "/" + e.id() + " ha un'immagine");
        }
    }

    private static void testMissingImage() throws Exception {
        Path mLogs = Files.createTempDirectory("clima-log");
        Log.configure(LogLevel.INFO, Map.of(), mLogs);
        Texture[] t = ClimateSprites.load(mLogs, element("manca.png", 0xFFFFFFFF, false));
        Log.shutdown();
        LogTest.assertEquals(0xFFFFFFFF, t[0].getPixel(N / 2, N / 2), "ripiego sulla sfumatura");
        String mLog = Files.readString(mLogs.resolve("engine.log"));
        LogTest.assertTrue(mLog.contains("[WARN ]") && mLog.contains("manca.png") && !mLog.contains("[ERROR]"), "un WARN col nome del file");
    }
}
