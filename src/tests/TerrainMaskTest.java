package tests;

import terrain.IntRect;
import terrain.TerrainMask;

/** Test headless della maschera di terreno: limiti, crateri, bedrock, regioni sporche, hash. */
public class TerrainMaskTest {

    public static void runAllTests() {
        testOutOfBounds();
        testCarveCircle();
        testBedrockSurvives();
        testDirtyRect();
        testDegenerateCarve();
        testHash();
        testSolidCountIsCheap();
        System.out.println("TUTTI I TEST TERRAINMASK PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static TerrainMask filled(int nW, int nH) {
        TerrainMask mMask = new TerrainMask(nW, nH);
        for (int y = 0; y < nH; y++) for (int x = 0; x < nW; x++) mMask.set(x, y, TerrainMask.DIRT);
        mMask.consumeDirtyRect();
        return mMask;
    }

    private static void testOutOfBounds() {
        TerrainMask mMask = new TerrainMask(100, 50);
        LogTest.assertTrue(mMask.isSolid(-1, 10), "fuori a sinistra = solido");
        LogTest.assertTrue(mMask.isSolid(100, 10), "fuori a destra = solido");
        LogTest.assertTrue(mMask.isSolid(10, -1), "fuori in alto = solido");
        LogTest.assertTrue(!mMask.isSolid(10, 50), "fuori in basso = vuoto");
        LogTest.assertTrue(!mMask.isSolid(10, 10), "interno vuoto");
    }

    private static void testCarveCircle() {
        TerrainMask mMask = filled(100, 50);
        int nRemoved = mMask.carveCircle(50, 25, 10);
        int nEmpty = 0;
        for (int y = 0; y < 50; y++) {
            for (int x = 0; x < 100; x++) {
                double fDx = x + 0.5 - 50, fDy = y + 0.5 - 25;
                boolean bInside = fDx * fDx + fDy * fDy <= 100.0;
                LogTest.assertTrue(mMask.isSolid(x, y) != bInside, "cella (" + x + "," + y + ") coerente col cerchio");
                if (!mMask.isSolid(x, y)) nEmpty++;
            }
        }
        LogTest.assertTrue(mMask.isSolid(50, 36), "(50,36) fuori dal raggio resta piena");
        LogTest.assertEquals(nEmpty, nRemoved, "celle tolte = celle vuote");
    }

    private static void testBedrockSurvives() {
        TerrainMask mMask = filled(100, 50);
        for (int y = 0; y < 50; y++) mMask.set(0, y, TerrainMask.BEDROCK);
        mMask.carveCircle(0, 25, 20);
        for (int y = 0; y < 50; y++) {
            LogTest.assertEquals(TerrainMask.BEDROCK, mMask.get(0, y), "bedrock intatto a y=" + y);
        }
        LogTest.assertTrue(!mMask.isSolid(5, 25), "dirt vicino scavato");
    }

    private static void testDirtyRect() {
        TerrainMask mMask = filled(100, 50);
        LogTest.assertTrue(mMask.consumeDirtyRect() == null, "nessuna regione sporca iniziale");
        mMask.carveCircle(5, 5, 10);
        LogTest.assertEquals(new IntRect(0, 0, 16, 16), mMask.consumeDirtyRect(), "bbox clippato");
        LogTest.assertTrue(mMask.consumeDirtyRect() == null, "regione consumata");
    }

    private static void testDegenerateCarve() {
        TerrainMask mMask = filled(100, 50);
        long nHash = mMask.hash();
        LogTest.assertEquals(0, mMask.carveCircle(50, 25, 0), "raggio 0");
        LogTest.assertEquals(0, mMask.carveCircle(50, 25, -3), "raggio negativo");
        LogTest.assertEquals(0, mMask.carveCircle(Double.NaN, 25, 10), "centro NaN");
        LogTest.assertEquals(0, mMask.carveCircle(50, 25, Double.POSITIVE_INFINITY), "raggio infinito");
        LogTest.assertEquals(0, mMask.carveCircle(-500, -500, 10), "centro fuori mappa");
        LogTest.assertEquals(nHash, mMask.hash(), "maschera invariata");
        for (int y = 0; y < 50; y++) mMask.set(0, y, TerrainMask.BEDROCK);
        int nRemoved = mMask.carveCircle(50, 25, 1e9);
        LogTest.assertEquals(99 * 50, nRemoved, "raggio enorme: tutto il dirt");
        LogTest.assertEquals(50, mMask.solidCount(), "resta solo il bedrock");
    }

    private static void testHash() {
        TerrainMask mA = filled(30, 20), mB = filled(30, 20);
        LogTest.assertEquals(mA.hash(), mB.hash(), "maschere uguali");
        mB.set(3, 4, TerrainMask.EMPTY);
        LogTest.assertTrue(mA.hash() != mB.hash(), "una cella diversa");
    }

    /** Letto a ogni esplosione: deve essere un contatore, non una scansione della mappa. */
    private static void testSolidCountIsCheap() {
        TerrainMask m = new TerrainMask(3840, 1080);
        for (int y = 500; y < 1080; y++) for (int x = 0; x < 3840; x++) m.set(x, y, TerrainMask.DIRT);
        m.set(0, 500, TerrainMask.BEDROCK);
        m.set(1, 500, TerrainMask.EMPTY);
        int nRemoved = m.carveCircle(1000, 500, 40);
        LogTest.assertEquals(3840 * 580 - 1 - nRemoved, m.solidCount(), "conteggio dopo set e crateri");
        long nStart = System.nanoTime();
        for (int i = 0; i < 1000; i++) m.solidCount();
        double fMs = (System.nanoTime() - nStart) / 1e6;
        LogTest.assertTrue(fMs < 50, "1000 letture in " + fMs + " ms");
    }
}
