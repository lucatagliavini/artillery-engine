package tests;

import core.debug.PngWriter;
import core.log.Log;
import core.log.LogLevel;
import graphics.weapon.Blasts;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;

/** Test headless dell'animazione delle esplosioni: fotogrammi, durata, misure, stili mancanti. */
public class BlastsTest {

    private static final double HEIGHT = 80;

    public static void runAllTests() throws Exception {
        Log.configure(LogLevel.OFF, Map.of(), null);
        testFrames();
        testMissing();
        testEmptyStyleIsSilent();
        Log.configure(LogLevel.INFO, Map.of(), null);
        System.out.println("TUTTI I TEST BLASTS PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    private static Path root(boolean bImage) throws Exception {
        Path mRoot = Files.createTempDirectory("armi"), mDir = mRoot.resolve("esplosioni").resolve("prova");
        Files.createDirectories(mDir);
        Files.writeString(mDir.resolve("esplosione.properties"), "frames.time=0.1\n");
        if (!bImage) return mRoot;
        int w = 400, h = 120;
        int[] p = new int[w * h];
        Arrays.fill(p, 0xFFFF00FF);
        int[][] mRects = {{10, 50, 30, 70}, {100, 10, 200, 110}, {300, 40, 340, 80}};
        for (int[] r : mRects) for (int y = r[1]; y < r[3]; y++) for (int x = r[0]; x < r[2]; x++) p[y * w + x] = 0xFFFF9900;
        PngWriter.write(mDir.resolve("esplosione.png"), w, h, p);
        return mRoot;
    }

    /** Tre fotogrammi da 0.1 s; il piu' largo copre DIAMETERS volte il raggio di riferimento. */
    private static void testFrames() throws Exception {
        Blasts b = new Blasts(root(true), HEIGHT);
        b.add("prova", 100, 200, 40, 5.0);
        LogTest.assertEquals(0, b.frame(0, 5.05), "primo");
        LogTest.assertEquals(2, b.frame(0, 5.25), "terzo");
        LogTest.assertEquals(-1, b.frame(0, 5.35), "finita");
        var s = b.sprites("prova", 4).get(1);
        TerrainCollisionTest.near(2 * Blasts.REACH * Blasts.REFERENCE_RADIUS, (s.texture().getWidth() - 2) * s.scale(), 1.5, "larghezza nel mondo");
        b.prune(5.25);
        LogTest.assertEquals(1, b.size(), "ancora in corso");
        b.prune(5.35);
        LogTest.assertEquals(0, b.size(), "tolta alla fine");
    }

    /** "explosion=" vuoto e' una scelta valida: nessun WARN. */
    private static void testEmptyStyleIsSilent() throws Exception {
        Blasts b = new Blasts(root(false), HEIGHT);
        String mLog = WeaponCatalogTest.logOf(() -> b.preload(""));
        LogTest.assertTrue(!mLog.contains("[WARN "), "nessun avviso: " + mLog);
    }

    /** Stile vuoto o senza immagine: nessuna animazione e nessun errore. */
    private static void testMissing() throws Exception {
        Blasts b = new Blasts(root(false), HEIGHT);
        b.add("prova", 0, 0, 40, 0);
        b.add("", 0, 0, 40, 0);
        LogTest.assertEquals(0, b.size(), "niente da disegnare");
    }
}
