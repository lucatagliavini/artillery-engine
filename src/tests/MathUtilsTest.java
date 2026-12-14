package tests;

import math.MathUtils;
import math.Vector2D;

/** Test headless di MathUtils: non richiede JavaFX ne' inizializzazioni esplicite. */
public class MathUtilsTest {

    public static void runAllTests() {
        testSinCosWithoutInit();
        testVectorRotateWithoutInit();
        testClampAndMap();
        System.out.println("TUTTI I TEST MATHUTILS PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    /** Le tabelle trigonometriche devono essere pronte al caricamento della classe. */
    private static void testSinCosWithoutInit() {
        assertNear(MathUtils.sin(MathUtils.HALF_PI), 1.0, 1e-3, "sin(PI/2)");
        assertNear(MathUtils.cos(0.0), 1.0, 1e-3, "cos(0)");
        assertNear(MathUtils.sin(MathUtils.PI), 0.0, 1e-3, "sin(PI)");
    }

    private static void testVectorRotateWithoutInit() {
        Vector2D vRotated = new Vector2D(1, 0).rotate(MathUtils.HALF_PI);
        assertNear(vRotated.getX(), 0.0, 1e-3, "rotate x");
        assertNear(vRotated.getY(), 1.0, 1e-3, "rotate y");
    }

    private static void testClampAndMap() {
        assertNear(MathUtils.clamp(5, 0, 3), 3.0, 0.0, "clamp");
        assertNear(MathUtils.map(5, 0, 10, 0, 100), 50.0, 1e-12, "map");
    }

    static void assertNear(double fActual, double fExpected, double fTolerance, String mWhat) {
        if (Math.abs(fActual - fExpected) > fTolerance) {
            throw new AssertionError(mWhat + ": atteso " + fExpected + ", ottenuto " + fActual);
        }
    }
}
