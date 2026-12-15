package tests;

import terrain.TerrainMask;
import terrain.TerrainQuery;
import terrain.TerrainQuery.Contact;

/** Test headless di raggi e ventagli di raggi sulla maschera del terreno. */
public class TerrainQueryTest {

    private static final double INF = Double.POSITIVE_INFINITY;

    public static void runAllTests() {
        testRaycastHitsFloor();
        testRaycastOutOfMap();
        testRaycastBadInput();
        testFanFloorNormal();
        testFanWallNormal();
        testFanMiss();
        testFanInsideSolid();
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

    private static void testFanFloorNormal() {
        Contact c = TerrainQuery.fan(solid(0, 150), 100, 146, 6, 0, 1, Math.PI, 9, 0);
        near(0, c.nx(), 0.05, "normale x");
        near(-1, c.ny(), 0.05, "normale y");
        near(4, c.minDist(), 0.5, "distanza");
    }

    private static void testFanWallNormal() {
        Contact c = TerrainQuery.fan(solid(150, 0), 146, 100, 6, 1, 0, Math.PI, 9, 0);
        near(-1, c.nx(), 0.05, "normale x");
        near(0, c.ny(), 0.05, "normale y");
    }

    private static void testFanMiss() {
        LogTest.assertTrue(TerrainQuery.fan(solid(0, 150), 100, 50, 6, 0, 1, Math.PI, 9, 5) == null, "aria libera");
    }

    private static void testFanInsideSolid() {
        Contact c = TerrainQuery.fan(solid(0, 0), 100, 100, 6, 1, 0, 2 * Math.PI, 18, 0);
        near(0, c.nx(), 1e-9, "normale x");
        near(-1, c.ny(), 1e-9, "normale verso l'alto");
        LogTest.assertEquals(0.0, c.minDist(), "distanza nulla");
        LogTest.assertEquals(18, c.hits(), "tutti i raggi colpiscono");
    }
}
