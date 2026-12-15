package tests;

import graphics.renderer2d.Camera2D;
import graphics.renderer2d.Viewport;
import math.Vector2D;

/** Test headless di Viewport (scaling FIT) e delle conversioni schermo<->mondo della Camera2D. */
public class ViewportTest {

    private static final double EPS = 1e-9;

    public static void runAllTests() {
        testFitWider();
        testFitTaller();
        testRoundTrip();
        testLetterboxClamp();
        testWholePixelBounds();
        testClampExcludesUpperBound();
        testZeroSizeIgnored();
        testCameraRoundTrip();
        testCameraMatchesJavaFxTransform();
        System.out.println("TUTTI I TEST VIEWPORT PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static void testFitWider() {
        Viewport mViewport = new Viewport(1280, 720);
        mViewport.resize(1920, 1200);
        MathUtilsTest.assertNear(mViewport.getScale(), 1.5, EPS, "scala 1920x1200");
        MathUtilsTest.assertNear(mViewport.getOffsetX(), 0.0, EPS, "offsetX 1920x1200");
        MathUtilsTest.assertNear(mViewport.getOffsetY(), 60.0, EPS, "offsetY 1920x1200");
    }

    private static void testFitTaller() {
        Viewport mViewport = new Viewport(1280, 720);
        mViewport.resize(1000, 1000);
        MathUtilsTest.assertNear(mViewport.getScale(), 0.78125, EPS, "scala 1000x1000");
        MathUtilsTest.assertNear(mViewport.getOffsetX(), 0.0, EPS, "offsetX 1000x1000");
        MathUtilsTest.assertNear(mViewport.getOffsetY(), 218.75, EPS, "offsetY 1000x1000");
    }

    private static void testRoundTrip() {
        Viewport mViewport = new Viewport(1280, 720);
        mViewport.resize(1920, 1200);
        assertVector(mViewport.virtualToWindow(640, 360), 960, 600, EPS, "virtualToWindow centro");
        assertVector(mViewport.windowToVirtual(960, 600), 640, 360, EPS, "windowToVirtual centro");
    }

    private static void testLetterboxClamp() {
        Viewport mViewport = new Viewport(1280, 720);
        mViewport.resize(1920, 1200);
        assertVector(mViewport.windowToVirtual(10, 10), 10.0 / 1.5, 0.0, EPS, "clamp nella banda alta");
        LogTest.assertTrue(!mViewport.isInsideGameArea(10, 10), "(10,10) fuori dall'area di gioco");
        LogTest.assertTrue(mViewport.isInsideGameArea(960, 600), "centro dentro l'area di gioco");
    }

    /** Bordi dell'area di gioco su pixel interi: i pixel coperti solo in parte vanno alle bande nere. */
    private static void testWholePixelBounds() {
        Viewport mViewport = new Viewport(1280, 720);
        mViewport.resize(1100, 800);   // area di gioco da y=90.625 a y=709.375
        LogTest.assertEquals(0, mViewport.innerLeft(), "1100x800: sinistra");
        LogTest.assertEquals(1100, mViewport.innerRight(), "1100x800: destra");
        LogTest.assertEquals(91, mViewport.innerTop(), "1100x800: alto");
        LogTest.assertEquals(709, mViewport.innerBottom(), "1100x800: basso");
        for (int nW = 320; nW <= 2600; nW += 7) {
            // Larghezza piena: gli errori di arrotondamento non devono mangiare una colonna.
            mViewport.resize(nW, 4000);
            LogTest.assertTrue(mViewport.innerLeft() == 0 && mViewport.innerRight() == nW, "larghezza piena " + nW);
        }
    }

    private static void testZeroSizeIgnored() {
        Viewport mViewport = new Viewport(1280, 720);
        mViewport.resize(1920, 1200);
        mViewport.resize(0, 0);
        mViewport.resize(800, -1);
        MathUtilsTest.assertNear(mViewport.getScale(), 1.5, EPS, "scala invariata dopo resize nulli");
    }

    private static void testCameraRoundTrip() {
        Camera2D mCamera = new Camera2D(100, 50, 2.0);
        mCamera.setAngle(0.3);
        Vector2D vScreen = mCamera.worldToScreen(321, -77, 1280, 720);
        assertVector(mCamera.screenToWorld(vScreen.getX(), vScreen.getY(), 1280, 720), 321, -77, 1e-6, "camera andata/ritorno");

        Camera2D mCentered = new Camera2D(640, 360, 1.0);
        assertVector(mCentered.screenToWorld(0, 0, 1280, 720), 0, 0, EPS, "camera centrata: angolo schermo = origine mondo");
    }

    /** worldToScreen deve coincidere con la trasformazione che applyTransform applica al GraphicsContext. */
    private static void testCameraMatchesJavaFxTransform() {
        Camera2D mCamera = new Camera2D(100, 50, 2.0);
        mCamera.setAngle(0.3);
        javafx.scene.transform.Affine mAffine = new javafx.scene.transform.Affine();
        mAffine.appendTranslation(1280 / 2.0, 720 / 2.0);
        mAffine.appendScale(2.0, 2.0);
        mAffine.appendRotation(Math.toDegrees(0.3));
        mAffine.appendTranslation(-100, -50);
        javafx.geometry.Point2D mExpected = mAffine.transform(321, -77);
        assertVector(mCamera.worldToScreen(321, -77, 1280, 720), mExpected.getX(), mExpected.getY(), 1e-6, "camera vs Affine JavaFX");
    }

    private static void assertVector(Vector2D vActual, double fX, double fY, double fTol, String mWhat) {
        MathUtilsTest.assertNear(vActual.getX(), fX, fTol, mWhat + " (x)");
        MathUtilsTest.assertNear(vActual.getY(), fY, fTol, mWhat + " (y)");
    }

    /** Il bordo destro/basso e' escluso: l'indice di cella non raggiunge mai larghezza/altezza. */
    private static void testClampExcludesUpperBound() {
        Viewport mViewport = new Viewport(1280, 720);
        math.Vector2D vPos = mViewport.windowToVirtual(5000, 5000);
        LogTest.assertTrue(vPos.getX() < 1280 && vPos.getY() < 720, "bordo escluso");
        LogTest.assertEquals(1279, (int) Math.floor(vPos.getX()), "ultima colonna");
        LogTest.assertEquals(719, (int) Math.floor(vPos.getY()), "ultima riga");
    }
}
