package tests;

import core.config.CameraSettings;
import graphics.renderer2d.Camera2D;
import graphics.renderer2d.CameraController;
import graphics.renderer2d.ShotCamera;
import graphics.renderer2d.StrikeCamera;
import math.Vector2D;

import java.util.ArrayList;
import java.util.List;

/** Test headless del controller di camera: smoothing, limiti di zoom e di mappa, zoom sul cursore. */
public class CameraControllerTest {

    private static final double DT = 1.0 / 120.0;
    private static final CameraSettings SETTINGS = new CameraSettings(10.0, 2.0, 1.15, 900.0, 2.5, 40);

    public static void runAllTests() {
        testSmoothConverges();
        testZoomLimits();
        testClampInsideMap();
        testCenteredWhenViewLarger();
        testZoomAtCursorKeepsPoint();
        testPanByScreen();
        testFrameBottom();
        testStrikeCamera();
        testStrikeFallIsGradual();
        testStrikeReleased();
        testStrikeTurnPassed();
        testStrikeTargetAtTop();
        testShotCameraFollowsAndStays();
        testShotCameraKeepsFastShotInView();
        testShotCameraReleased();
        testLookMovesTheView();
        testLookKeepsTheTarget();
        testLookStopsAtTheMapEdge();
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
        StrikeCamera s = new StrikeCamera(mCtrl, 1280, 720);
        LogTest.assertTrue(!s.update(false, () -> null, List.of(), DT), "niente da fare");
        MathUtilsTest.assertNear(mCtrl.targetZoom(), 1.5, 1e-12, "zoom invariato");
        s.update(true, () -> null, List.of(), DT);
        MathUtilsTest.assertNear(mCtrl.targetZoom(), mCtrl.minZoom(), 1e-12, "scelta del punto: mappa intera");
        LogTest.assertTrue(!s.update(true, () -> null, List.of(), DT), "ancora in scelta");
        LogTest.assertTrue(s.update(false, () -> null, List.of(), DT), "arma cambiata: scelta finita, una volta");
        MathUtilsTest.assertNear(mCtrl.targetZoom(), 1.5, 1e-12, "torna lo zoom di prima");
        LogTest.assertTrue(!s.update(false, () -> null, List.of(), DT), "poi piu' niente");
    }

    private static final Vector2D TARGET = new Vector2D(1000, 650);
    private static final double DROP_Y = 20;

    /** Le 5 bombe dell'arma di serie, sganciate ogni 40 px da un aereo a 600 px/s; vive fino alla quota del bersaglio. */
    private static List<Vector2D> bombs(double t) {
        List<Vector2D> l = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            double fFall = t - i * 40 / 600.0, y = DROP_Y + 450 * fFall * fFall;
            if (fFall >= 0 && y < TARGET.getY()) l.add(new Vector2D(920 + 40 * i, y));
        }
        return l;
    }

    private static void inView(Camera2D c, Vector2D v, String mWhat) {
        double z = c.getZoom(), dx = Math.abs(v.getX() - c.getPosition().getX()) * z, dy = Math.abs(v.getY() - c.getPosition().getY()) * z;
        LogTest.assertTrue(dx <= 640 && dy <= 360, mWhat + " fuori vista: " + dx + ", " + dy + " zoom " + z);
    }

    /** Camera all'inizio della caduta: mappa intera gia' raggiunta. */
    private static StrikeCamera falling(CameraController mCtrl, double fZoom) {
        mCtrl.setTargetZoom(fZoom);
        StrikeCamera s = new StrikeCamera(mCtrl, 1280, 720);
        for (int i = 0; i < 240; i++) {
            s.update(true, () -> TARGET, List.of(), DT);
            mCtrl.update(DT);
        }
        return s;
    }

    /** Dallo sgancio all'impatto lo zoom cresce per gradi, con bombe e bersaglio sempre in vista. */
    private static void testStrikeFallIsGradual() {
        double fHalf = Math.sqrt((335 - DROP_Y) / 450), fEnd = Math.sqrt((650 - DROP_Y) / 450) + 4 * 40 / 600.0;
        for (double fZoom : new double[] {1.0, 2.0}) {
            Camera2D mCamera = new Camera2D(1920, 540, 1.0);
            CameraController mCtrl = controller(mCamera, 3840, 1080);
            StrikeCamera s = falling(mCtrl, fZoom);
            double fLast = mCamera.getZoom();
            boolean bHalf = false;
            for (double t = 0; t < fEnd + 1.5; t += DT) {
                List<Vector2D> l = bombs(t);
                s.update(false, () -> TARGET, l, DT);
                mCtrl.update(DT);
                double z = mCamera.getZoom();
                LogTest.assertTrue(z >= fLast - 1e-9 && z / fLast <= 1.05, "zoom da " + fLast + " a " + z + " a t=" + t);
                for (Vector2D v : l) inView(mCamera, v, "bomba a t=" + t);
                inView(mCamera, TARGET, "bersaglio a t=" + t);
                if (!bHalf && t >= fHalf) {
                    bHalf = true;
                    LogTest.assertTrue(z < 0.9 * fZoom, "a meta' caduta non e' gia' arrivata: " + z);
                }
                fLast = z;
            }
            CameraController mToday = controller(new Camera2D(1000, 650, fZoom), 3840, 1080);
            mToday.setTargetZoom(fZoom);
            mToday.moveTo(TARGET.getX(), TARGET.getY());
            mToday.snap();
            MathUtilsTest.assertNear(mCamera.getZoom(), fZoom, 1e-2, "zoom finale");
            MathUtilsTest.assertNear(mCamera.getPosition().getX(), mToday.targetPosition().getX(), 1, "x finale");
            MathUtilsTest.assertNear(mCamera.getPosition().getY(), mToday.targetPosition().getY(), 1, "y finale");
        }
    }

    private static void testStrikeReleased() {
        CameraController mCtrl = controller(new Camera2D(1920, 540, 1.0), 3840, 1080);
        StrikeCamera s = falling(mCtrl, 1.0);
        for (double t = 0; t < 0.6; t += DT) s.update(false, () -> TARGET, bombs(t), DT);
        s.release();
        mCtrl.moveTo(2000, 500);
        double z = mCtrl.targetZoom();
        for (double t = 0.6; t < 3; t += DT) s.update(false, () -> TARGET, bombs(t), DT);
        MathUtilsTest.assertNear(mCtrl.targetPosition().getX(), 2000, 1e-9, "spostata a mano: resta al giocatore");
        MathUtilsTest.assertNear(mCtrl.targetZoom(), z, 1e-12, "zoom del giocatore");
        s.update(true, () -> TARGET, List.of(), DT);
        s.update(false, () -> TARGET, bombs(0), DT);
        for (double t = 0; t < 3; t += DT) s.update(false, () -> TARGET, bombs(t), DT);
        MathUtilsTest.assertNear(mCtrl.targetPosition().getX(), 1000, 1e-9, "l'incursione dopo si segue di nuovo");
    }

    /** Bersaglio all'altezza dello sgancio: niente divisioni per zero, si arriva comunque. */
    /** Turno passato durante la caduta: la camera resta sul personaggio nuovo e lo zoom torna quello di prima. */
    private static void testStrikeTurnPassed() {
        CameraController mCtrl = controller(new Camera2D(1920, 540, 1.0), 3840, 1080);
        StrikeCamera s = falling(mCtrl, 1.0);
        for (double t = 0; t < 0.6; t += DT) s.update(false, () -> TARGET, bombs(t), DT);
        s.turnPassed();
        mCtrl.moveTo(2500, 500);
        for (int i = 0; i < 100; i++) s.update(false, () -> TARGET, List.of(), DT);
        MathUtilsTest.assertNear(mCtrl.targetPosition().getX(), 2500, 1e-9, "resta sul personaggio nuovo");
        MathUtilsTest.assertNear(mCtrl.targetZoom(), 1.0, 1e-9, "zoom di prima");
        mCtrl.setTargetZoom(1.5);
        s.turnPassed();
        MathUtilsTest.assertNear(mCtrl.targetZoom(), 1.5, 1e-9, "senza incursione lo zoom non cambia");
    }

    private static void testStrikeTargetAtTop() {
        for (double y : new double[] {DROP_Y, DROP_Y - 10}) {
            Camera2D mCamera = new Camera2D(1920, 540, 1.0);
            CameraController mCtrl = controller(mCamera, 3840, 1080);
            StrikeCamera s = falling(mCtrl, 1.0);
            Vector2D vTop = new Vector2D(1000, y);
            for (double t = 0; t < 1; t += DT) {
                s.update(false, () -> vTop, t < DT ? List.of(new Vector2D(1000, DROP_Y)) : List.of(), DT);
                mCtrl.update(DT);
                LogTest.assertTrue(Double.isFinite(mCamera.getZoom()) && Double.isFinite(mCamera.getPosition().getY()), "valori finiti");
            }
            MathUtilsTest.assertNear(mCamera.getPosition().getX(), 1000, 2, "sul bersaglio");
            MathUtilsTest.assertNear(mCamera.getZoom(), 1, 0.02, "zoom di prima");
        }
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

    private static void run(CameraController mCtrl, double fSeconds) {
        for (int i = 0; i < Math.round(fSeconds / DT); i++) mCtrl.update(DT);
    }

    /** Lo sguardo e' in px schermo: a zoom doppio la vista si sposta di meta' mondo. */
    private static void testLookMovesTheView() {
        for (double fZoom : new double[] {1, 2}) {
            Camera2D mCamera = new Camera2D(1920, 540, fZoom);
            CameraController mCtrl = controller(mCamera, 3840, 1080);
            mCtrl.setTargetZoom(fZoom);
            mCtrl.moveTo(1500, 540);
            mCtrl.look(500, 0);
            run(mCtrl, 2);
            MathUtilsTest.assertNear(mCamera.getPosition().getX(), 1500 + 500 / fZoom, 0.5, "sguardo a zoom " + fZoom);
            MathUtilsTest.assertNear(mCamera.getPosition().getY(), 540, 0.5, "y ferma a zoom " + fZoom);
        }
    }

    private static void testLookKeepsTheTarget() {
        Camera2D mCamera = new Camera2D(1500, 540, 1);
        CameraController mCtrl = controller(mCamera, 3840, 1080);
        mCtrl.moveTo(1500, 540);
        mCtrl.look(500, 0);
        run(mCtrl, 2);
        MathUtilsTest.assertNear(mCtrl.targetPosition().getX(), 1500, 1e-9, "l'obiettivo non vede lo sguardo");
        mCtrl.look(0, 0);
        run(mCtrl, 2);
        MathUtilsTest.assertNear(mCamera.getPosition().getX(), 1500, 0.5, "al rilascio torna sull'obiettivo");
        mCtrl.look(500, 0);
        run(mCtrl, 2);
        mCtrl.moveTo(1000, 540);
        run(mCtrl, 2);
        MathUtilsTest.assertNear(mCamera.getPosition().getX(), 1500, 0.5, "obiettivo nuovo durante lo sguardo");
        mCtrl.look(0, 0);
        run(mCtrl, 2);
        MathUtilsTest.assertNear(mCamera.getPosition().getX(), 1000, 0.5, "al rilascio va sull'obiettivo nuovo");
    }

    /** Oltre il bordo non resta spostamento accumulato: al rilascio la vista riparte allo step dopo. */
    private static void testLookStopsAtTheMapEdge() {
        Camera2D mCamera = new Camera2D(3000, 540, 1);
        CameraController mCtrl = controller(mCamera, 3840, 1080);
        mCtrl.moveTo(3000, 540);
        mCtrl.look(5000, 0);
        run(mCtrl, 2);
        MathUtilsTest.assertNear(mCamera.getPosition().getX(), 3840 - 640, 0.5, "si ferma al limite della mappa");
        double x = mCamera.getPosition().getX();
        mCtrl.look(4900, 0);
        mCtrl.update(DT);
        LogTest.assertTrue(mCamera.getPosition().getX() <= 3200, "sempre dentro la mappa");
        mCtrl.look(0, 0);
        mCtrl.update(DT);
        LogTest.assertTrue(mCamera.getPosition().getX() < x - 1, "al rilascio torna subito: " + mCamera.getPosition().getX());
        MathUtilsTest.assertNear(mCtrl.targetPosition().getX(), 3000, 1e-9, "obiettivo intatto");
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
