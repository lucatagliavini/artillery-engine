package tests;

import terrain.TerrainMask;
import terrain.TerrainQuery;
import terrain.TerrainQuery.Contact;

/** Test headless di raggi, contatti e avanzamento di un cerchio sulla maschera del terreno. */
public class TerrainQueryTest {

    private static final double INF = Double.POSITIVE_INFINITY;

    public static void runAllTests() {
        testRaycastHitsFloor();
        testRaycastOutOfMap();
        testRaycastBadInput();
        testTouchNormals();
        testTouchSeesSinglePixel();
        testTouchMiss();
        testTouchInsideSolid();
        testSweep();
        testBlocker();
        testSupported();
        System.out.println("TUTTI I TEST TERRAINQUERY PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    /** Maschera 200x200 con DIRT per x >= fromX e y >= fromY. */
    private static TerrainMask solid(int nFromX, int nFromY) {
        TerrainMask m = new TerrainMask(200, 200);
        for (int y = nFromY; y < 200; y++) for (int x = nFromX; x < 200; x++) m.set(x, y, TerrainMask.DIRT);
        return m;
    }

    private static void near(double fExpected, double fActual, double fTolerance, String mWhat) {
        LogTest.assertTrue(Math.abs(fExpected - fActual) <= fTolerance, mWhat + ": atteso " + fExpected + ", ottenuto " + fActual);
    }

    private static void testRaycastHitsFloor() {
        TerrainMask m = solid(0, 150);
        near(50, TerrainQuery.raycast(m, 100, 100, 0, 1, 100), 0.5, "pavimento");
        near(50, TerrainQuery.raycast(m, 100, 100, 0, 7, 100), 0.5, "direzione non unitaria");
        near(49.7, TerrainQuery.raycast(m, 100, 100.3, 0, 1, 100), 0.01, "distanza precisa, non a passi di mezzo pixel");
        LogTest.assertEquals(INF, TerrainQuery.raycast(m, 100, 100, 0, -1, 50), "nessun soffitto entro 50");
        LogTest.assertEquals(INF, TerrainQuery.raycast(m, 100, 100, 0, 1, 49), "troppo corto");
    }

    private static void testRaycastOutOfMap() {
        TerrainMask m = solid(200, 200);
        near(5, TerrainQuery.raycast(m, 5, 100, -1, 0, 50), 0.5, "bordo sinistro");
        LogTest.assertEquals(INF, TerrainQuery.raycast(m, 100, 190, 0, 1, 100), "sotto la mappa e' vuoto");
    }

    private static void testRaycastBadInput() {
        TerrainMask m = solid(0, 0);
        LogTest.assertEquals(INF, TerrainQuery.raycast(m, 100, 100, 0, 0, 50), "direzione nulla");
        LogTest.assertEquals(INF, TerrainQuery.raycast(m, 100, 100, Double.NaN, 1, 50), "direzione NaN");
        LogTest.assertEquals(INF, TerrainQuery.raycast(solid(200, 200), 100, 100, 0, 1, INF), "lunghezza infinita: termina");
    }

    private static void testTouchNormals() {
        Contact mFloor = TerrainQuery.touch(solid(0, 150), 100.3, 146, 6, 0, 18);
        near(0, mFloor.nx(), 0.05, "pavimento: normale x");
        near(-1, mFloor.ny(), 0.05, "pavimento: normale y");
        near(4, mFloor.minDist(), 1e-9, "pavimento: distanza esatta");
        near(-1, mFloor.nearY(), 1e-9, "pavimento: direzione della cella piu' vicina");
        Contact mWall = TerrainQuery.touch(solid(150, 0), 146, 100.3, 6, 0, 18);
        near(-1, mWall.nx(), 0.05, "parete: normale x");
        near(0, mWall.ny(), 0.05, "parete: normale y");
    }

    private static void testTouchSeesSinglePixel() {
        TerrainMask m = new TerrainMask(200, 200);
        m.set(100, 100, TerrainMask.DIRT);
        for (int i = 0; i < 360; i++) {
            double a = Math.toRadians(i), x = 100.5 + 11 * Math.cos(a), y = 100.5 + 11 * Math.sin(a);
            Contact c = TerrainQuery.touch(m, x, y, 11, 0, 18);
            LogTest.assertTrue(c != null && c.minDist() < 11, "pixel isolato visto da " + i + " gradi");
            LogTest.assertTrue(c.nx() * Math.cos(a) + c.ny() * Math.sin(a) > 0.99, "normale che allontana, " + i + " gradi");
        }
    }

    private static void testTouchMiss() {
        LogTest.assertTrue(TerrainQuery.touch(solid(0, 150), 100, 50, 6, 5, 18) == null, "aria libera");
    }

    private static void testTouchInsideSolid() {
        Contact c = TerrainQuery.touch(solid(0, 0), 100.5, 100.5, 6, 0, 18);
        near(0, c.nx(), 1e-9, "normale x");
        near(-1, c.ny(), 1e-9, "normale verso l'alto");
        LogTest.assertEquals(0.0, c.minDist(), "distanza nulla");
    }

    private static void testSweep() {
        TerrainMask m = solid(0, 150);
        near(44, TerrainQuery.sweep(m, 100.3, 100, 6, 0, 1, 60), 1e-9, "caduta fino al pavimento");
        LogTest.assertEquals(INF, TerrainQuery.sweep(m, 100.3, 100, 6, 0, 1, 43), "troppo corto");
        LogTest.assertEquals(INF, TerrainQuery.sweep(m, 100.3, 144, 6, 1, 0, 50), "scorre lungo il pavimento");
        LogTest.assertEquals(INF, TerrainQuery.sweep(m, 100.3, 144, 6, 0, -1, 50), "si allontana");
        TerrainMask mPixel = new TerrainMask(200, 200);
        mPixel.set(100, 100, TerrainMask.DIRT);
        near(34, TerrainQuery.sweep(mPixel, 60, 100.5, 6, 1, 0, 60), 1e-9, "faccia di un pixel");
        near(40 - Math.sqrt(36 - 25), TerrainQuery.sweep(mPixel, 60, 95, 6, 1, 0, 60), 1e-9, "spigolo di un pixel");
        LogTest.assertEquals(INF, TerrainQuery.sweep(mPixel, 60, 93.9, 6, 1, 0, 60), "passa appena sopra");
    }

    private static void testBlocker() {
        // Fessura larga quanto il corpo, con un sasso sotto a destra.
        TerrainMask m = new TerrainMask(200, 200);
        TerrainCollisionTest.fill(m, 0, 0, 94, 200, TerrainMask.DIRT);
        m.set(103, 104, TerrainMask.DIRT);
        double d = Math.hypot(3, 4);
        LogTest.assertTrue(TerrainQuery.blocker(m, 100, 100, 6, 0.1, 1, -1) == null, "strada libera");
        near(1, TerrainQuery.blocker(m, 100, 100, 6, 0.1, -1, 0).getX(), 1e-9, "parete a sinistra");
        near(-4 / d, TerrainQuery.blocker(m, 100, 100, 6, 0.1, 0, 1).getY(), 1e-9, "verso il basso ferma il sasso");
    }

    private static void testSupported() {
        TerrainMask m = solid(0, 150);
        LogTest.assertTrue(TerrainQuery.supported(m, 100, 143.5, 6, 1), "appoggiato entro 1 px");
        LogTest.assertTrue(!TerrainQuery.supported(m, 100, 142.5, 6, 1), "sospeso");
        LogTest.assertTrue(!TerrainQuery.supported(m, 100, 220, 6, 1), "un soffitto non regge");
    }
}
