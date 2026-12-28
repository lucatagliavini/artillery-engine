package tests;

import core.config.CameraSettings;
import graphics.renderer2d.Camera2D;
import graphics.renderer2d.CameraController;
import graphics.renderer2d.ShotCamera;
import graphics.renderer2d.StrikeCamera;
import math.Vector2D;

/** Test headless del controller di camera: smoothing, limiti di zoom e di mappa, zoom sul cursore. */
public class CameraControllerTest {

    private static final double DT = 1.0 / 120.0;
    private static final CameraSettings SETTINGS = new CameraSettings(10.0, 2.0, 1.15, 900.0, 40);

    public static void runAllTests() {
        testSmoothConverges();
        testZoomLimits();
        testClampInsideMap();
        testCenteredWhenViewLarger();
        testZoomAtCursorKeepsPoint();
        testPanByScreen();
        testFrameBottom();
        testStrikeCamera();
        testShotCameraFollowsAndStays();
        testShotCameraKeepsFastShotInView();
        testShotCameraReleased();
        System.out.println("TUTTI I TEST CAMERACONTROLLER PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static CameraController controller(Camera2D mCamera, double fWorldW, double fWorldH) {
        CameraController mCtrl = new CameraController(mCamera, 1280, 720, SETTINGS);
        mCtrl.setWorldBounds(fWorldW, fWorldH);
        return mCtrl;
    }

    private static void testStrikeCamera() {
        CameraController mCtrl = controller(new Camera2D(1920, 540, 1.0), 3840, 1080);
        mCtrl.setTargetZoom(1.5);
        StrikeCamera s = new StrikeCamera(mCtrl);
        LogTest.assertTrue(!s.update(false), "niente da fare");
        MathUtilsTest.assertNear(mCtrl.targetZoom(), 1.5, 1e-12, "zoom invariato");
        s.update(true);
        MathUtilsTest.assertNear(mCtrl.targetZoom(), mCtrl.minZoom(), 1e-12, "scelta del punto: mappa intera");
        LogTest.assertTrue(!s.update(true), "ancora in scelta");
        LogTest.assertTrue(s.update(false), "scelta finita, una volta");
        MathUtilsTest.assertNear(mCtrl.targetZoom(), 1.5, 1e-12, "torna lo zoom di prima");
        LogTest.assertTrue(!s.update(false), "poi piu' niente");
    }

    private static void testShotCameraFollowsAndStays() {
        CameraController mCtrl = controller(new Camera2D(1920, 540, 1.0), 3840, 1080);
        ShotCamera s = new ShotCamera(mCtrl);
        mCtrl.moveTo(1000, 500);
        s.update(null);
        MathUtilsTest.assertNear(mCtrl.targetPosition().getX(), 1000, 1e-9, "niente in volo: camera ferma");
        s.update(new Vector2D(1500, 400));
        s.update(new Vector2D(1600, 450));
        MathUtilsTest.assertNear(mCtrl.targetPosition().getX(), 1600, 1e-9, "segue il colpo (x)");
        MathUtilsTest.assertNear(mCtrl.targetPosition().getY(), 450, 1e-9, "segue il colpo (y)");
        s.update(null);
        MathUtilsTest.assertNear(mCtrl.targetPosition().getX(), 1600, 1e-9, "esploso: resta sul punto");
    }

    /** Colpo alla velocita' massima delle armi di serie, allo zoom massimo: resta sullo schermo. */
    private static void testShotCameraKeepsFastShotInView() {
        Camera2D mCamera = new Camera2D(600, 540, 2.0);
        CameraController mCtrl = controller(mCamera, 3840, 1080);
        mCtrl.setTargetZoom(2.0);
        ShotCamera s = new ShotCamera(mCtrl);
        for (double x = 600; x < 3000; x += 1500 * DT) {
            s.update(new Vector2D(x, 540));
            mCtrl.update(DT);
            LogTest.assertTrue(Math.abs(x - mCamera.getPosition().getX()) < 1280 / 2.0 / 2.0, "colpo in vista a x=" + x);
        }
    }

    private static void testShotCameraReleased() {
        CameraController mCtrl = controller(new Camera2D(1920, 540, 1.0), 3840, 1080);
        ShotCamera s = new ShotCamera(mCtrl);
        s.update(new Vector2D(1500, 500));
        s.release();
        mCtrl.moveTo(1000, 500);
        s.update(new Vector2D(1600, 500));
        MathUtilsTest.assertNear(mCtrl.targetPosition().getX(), 1000, 1e-9, "spostata a mano: lascia andare il colpo");
        s.update(null);
        s.update(new Vector2D(2000, 500));
        MathUtilsTest.assertNear(mCtrl.targetPosition().getX(), 2000, 1e-9, "il colpo dopo si segue di nuovo");
    }

    private static void testSmoothConverges() {
        Camera2D mCamera = new Camera2D(1920, 540, 1.0);
        CameraController mCtrl = controller(mCamera, 3840, 1080);
        mCtrl.moveTo(2000, 500);
        for (int i = 0; i < 240; i++) mCtrl.update(DT);
        MathUtilsTest.assertNear(mCamera.getPosition().getX(), 2000, 0.5, "x raggiunta");
        MathUtilsTest.assertNear(mCamera.getPosition().getY(), 500, 0.5, "y raggiunta");
    }

    private static void testZoomLimits() {
        CameraController mCtrl = controller(new Camera2D(1920, 540, 1.0), 3840, 1080);
        MathUtilsTest.assertNear(mCtrl.minZoom(), 1.0 / 3.0, 1e-12, "zoom minimo = mappa intera");
        mCtrl.setTargetZoom(0.01);
        MathUtilsTest.assertNear(mCtrl.targetZoom(), mCtrl.minZoom(), 1e-12, "clamp al minimo");
        mCtrl.setTargetZoom(99);
        MathUtilsTest.assertNear(mCtrl.targetZoom(), 2.0, 1e-12, "clamp al massimo");
    }

    private static void testClampInsideMap() {
        Camera2D mCamera = new Camera2D(1920, 540, 1.0);
        CameraController mCtrl = controller(mCamera, 3840, 1080);
        mCtrl.moveTo(0, 0);
        mCtrl.snap();
        mCtrl.update(DT);
        MathUtilsTest.assertNear(mCamera.getPosition().getX(), 640, 1e-9, "x dentro la mappa");
        MathUtilsTest.assertNear(mCamera.getPosition().getY(), 360, 1e-9, "y dentro la mappa");
    }

    private static void testCenteredWhenViewLarger() {
        Camera2D mCamera = new Camera2D(100, 100, 1.0);
        CameraController mCtrl = controller(mCamera, 3840, 1080);
        mCtrl.setTargetZoom(0.0);
        mCtrl.snap();
        mCtrl.update(DT);
        MathUtilsTest.assertNear(mCamera.getPosition().getX(), 1920, 1e-9, "x al centro a zoom minimo");
        MathUtilsTest.assertNear(mCamera.getPosition().getY(), 540, 1e-9, "y al centro a zoom minimo");

        Camera2D mSmall = new Camera2D(0, 0, 1.0);
        CameraController mCtrlSmall = controller(mSmall, 1000, 500);
        mCtrlSmall.setTargetZoom(1.0);
        mCtrlSmall.moveTo(0, 0);
        mCtrlSmall.snap();
        for (int i = 0; i < 10; i++) mCtrlSmall.update(DT);
        MathUtilsTest.assertNear(mSmall.getPosition().getX(), 500, 1e-9, "mappa piccola: x al centro");
        MathUtilsTest.assertNear(mSmall.getPosition().getY(), 250, 1e-9, "mappa piccola: y al centro");
    }

    private static void testZoomAtCursorKeepsPoint() {
        Camera2D mCamera = new Camera2D(1920, 540, 1.0);
        CameraController mCtrl = controller(mCamera, 3840, 1080);
        mCtrl.snap();
        Vector2D vWorld = mCamera.screenToWorld(900, 200, 1280, 720);
        mCtrl.zoomAtScreen(1.5, 900, 200);
        mCtrl.snap();
        Vector2D vScreen = mCamera.worldToScreen(vWorld.getX(), vWorld.getY(), 1280, 720);
        MathUtilsTest.assertNear(vScreen.getX(), 900, 1e-6, "punto sotto il cursore (x)");
        MathUtilsTest.assertNear(vScreen.getY(), 200, 1e-6, "punto sotto il cursore (y)");
        MathUtilsTest.assertNear(mCamera.getZoom(), 1.5, 1e-12, "zoom applicato");
    }

    private static void testPanByScreen() {
        Camera2D mCamera = new Camera2D(1920, 540, 1.0);
        CameraController mCtrl = controller(mCamera, 3840, 1080);
        mCtrl.setTargetZoom(2.0);
        mCtrl.snap();
        double fBefore = mCtrl.targetPosition().getX();
        mCtrl.panByScreen(100, 0);
        MathUtilsTest.assertNear(mCtrl.targetPosition().getX(), fBefore - 50, 1e-9, "pan diviso per lo zoom");
    }

    /** Inquadratura iniziale: centrata in x, appoggiata al fondo della mappa (dove c'e' l'acqua). */
    private static void testFrameBottom() {
        Camera2D mCamera = new Camera2D(0, 0, 1.0);
        CameraController mCtrl = controller(mCamera, 3840, 1080);
        mCtrl.frameBottom();
        mCtrl.update(DT);
        MathUtilsTest.assertNear(mCamera.getPosition().getX(), 1920, 1e-9, "x al centro della mappa");
        MathUtilsTest.assertNear(mCamera.getPosition().getY(), 1080 - 360, 1e-9, "bordo inferiore della vista = fondo mappa");
    }
}
