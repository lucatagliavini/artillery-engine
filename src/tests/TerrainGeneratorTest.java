package tests;

import core.config.ConfigLoader;
import core.config.MapSettings;
import core.log.Log;
import core.log.LogLevel;
import terrain.TerrainGenerator;
import terrain.TerrainMask;

import java.nio.file.Path;
import java.util.Map;
import java.util.OptionalLong;

/** Test headless del generatore: determinismo, bordi, proporzioni, pezzi isolati, tempi. */
public class TerrainGeneratorTest {

    private static final int W = 3840, H = 1080;

    public static void runAllTests() {
        Log.configure(LogLevel.ERROR, Map.of(), null);
        MapSettings mSettings = MapSettings.from(ConfigLoader.load(Path.of("non-esiste", "map.properties")));
        Log.configure(LogLevel.INFO, Map.of(), null);
        testSameSeedSameMap(mSettings);
        testDifferentSeed(mSettings);
        TerrainMask mMask = TerrainGenerator.generate(W, H, 7, mSettings);
        testBorders(mMask, mSettings);
        testHasLandAndSky(mMask, mSettings);
        testNoSmallChunks(mMask, mSettings);
        testPerformance(mSettings);
        testResolveSeed();
        testCavesFadeNearSurface();
        System.out.println("TUTTI I TEST TERRAINGENERATOR PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static void testSameSeedSameMap(MapSettings s) {
        LogTest.assertEquals(TerrainGenerator.generate(W, H, 123, s).hash(),
                TerrainGenerator.generate(W, H, 123, s).hash(), "stesso seed, stessa mappa");
    }

    private static void testDifferentSeed(MapSettings s) {
        LogTest.assertTrue(TerrainGenerator.generate(W, H, 123, s).hash()
                != TerrainGenerator.generate(W, H, 124, s).hash(), "seed diversi, mappe diverse");
    }

    private static void testBorders(TerrainMask m, MapSettings s) {
        int b = s.borderThickness();
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < b; x++) {
                LogTest.assertEquals(TerrainMask.BEDROCK, m.get(x, y), "muro sinistro");
                LogTest.assertEquals(TerrainMask.BEDROCK, m.get(W - 1 - x, y), "muro destro");
            }
        }
        for (int x = 0; x < W; x++) {
            for (int y = 0; y < b; y++) LogTest.assertEquals(TerrainMask.BEDROCK, m.get(x, y), "muro alto");
        }
    }

    private static void testHasLandAndSky(TerrainMask m, MapSettings s) {
        int b = s.borderThickness();
        long nSolid = 0, nTotal = 0;
        for (int y = b; y < H; y++) {
            for (int x = b; x < W - b; x++) {
                nTotal++;
                if (m.isSolid(x, y)) nSolid++;
            }
        }
        double fRatio = (double) nSolid / nTotal;
        LogTest.assertTrue(fRatio >= 0.2 && fRatio <= 0.8, "solido interno tra 20% e 80%: " + fRatio);
        int nEmptyRow = 0;
        for (int x = b; x < W - b; x++) if (!m.isSolid(x, b + 1)) nEmptyRow++;
        LogTest.assertTrue(nEmptyRow >= 0.9 * (W - 2 * b), "cielo sotto il muro alto");
    }

    private static void testNoSmallChunks(TerrainMask m, MapSettings s) {
        boolean[] mSeen = new boolean[W * H];
        int[] mStack = new int[W * H];
        for (int nStart = 0; nStart < W * H; nStart++) {
            if (mSeen[nStart] || m.get(nStart % W, nStart / W) != TerrainMask.DIRT) continue;
            int nTop = 0, nSize = 0;
            mStack[nTop++] = nStart;
            mSeen[nStart] = true;
            while (nTop > 0) {
                int i = mStack[--nTop];
                nSize++;
                int x = i % W, y = i / W;
                int[][] mNext = {{x - 1, y}, {x + 1, y}, {x, y - 1}, {x, y + 1}};
                for (int[] p : mNext) {
                    if (p[0] < 0 || p[0] >= W || p[1] < 0 || p[1] >= H) continue;
                    int j = p[1] * W + p[0];
                    if (!mSeen[j] && m.get(p[0], p[1]) == TerrainMask.DIRT) {
                        mSeen[j] = true;
                        mStack[nTop++] = j;
                    }
                }
            }
            LogTest.assertTrue(nSize >= s.minChunkPixels(), "pezzo isolato di " + nSize + " celle");
        }
    }

    private static void testPerformance(MapSettings s) {
        long nStart = System.nanoTime();
        TerrainGenerator.generate(W, H, 99, s);
        long nMs = (System.nanoTime() - nStart) / 1_000_000;
        LogTest.assertTrue(nMs < 3000, "generazione troppo lenta: " + nMs + " ms");
    }

    private static void testResolveSeed() {
        LogTest.assertEquals(5L, TerrainGenerator.resolveSeed(OptionalLong.of(5)), "seed configurato");
        LogTest.assertTrue(TerrainGenerator.resolveSeed(OptionalLong.empty())
                != TerrainGenerator.resolveSeed(OptionalLong.empty()), "seed casuali diversi");
    }

    /**
     * Le cavita' si attenuano vicino alla superficie invece di essere tagliate a una
     * profondita' fissa (che lascia bordi dritti): con soglia -1 (tutto cavita') la fascia
     * tra caveMinDepth e 2*caveMinDepth sotto la superficie e' solo in parte svuotata.
     */
    private static void testCavesFadeNearSurface() {
        try {
            java.nio.file.Path mDir = java.nio.file.Files.createTempDirectory("cave");
            java.nio.file.Files.writeString(mDir.resolve("map.properties"),
                    "terrain.caveThreshold=-1\nterrain.minChunkPixels=0\nterrain.edgeFalloff=0\n");
            Log.configure(LogLevel.ERROR, Map.of(), null);
            MapSettings s = MapSettings.from(ConfigLoader.load(mDir.resolve("map.properties")));
            Log.configure(LogLevel.INFO, Map.of(), null);
            TerrainMask m = TerrainGenerator.generate(1000, 1080, 3, s);
            int nSolid = 0, nTotal = 0;
            for (int x = 100; x < 900; x++) {
                int nTop = 0;
                while (nTop < 1080 && !m.isSolid(x, nTop) || nTop < s.borderThickness()) nTop++;
                for (int d = s.caveMinDepth() + 5; d < 2 * s.caveMinDepth() - 5; d++) {
                    if (nTop + d >= 1080) break;
                    nTotal++;
                    if (m.isSolid(x, nTop + d)) nSolid++;
                }
            }
            LogTest.assertTrue(nTotal > 0 && nSolid > 0 && nSolid < nTotal,
                    "fascia di transizione parziale: solide " + nSolid + " su " + nTotal);
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }
}
