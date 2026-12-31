package tests;

import core.config.CameraSettings;
import graphics.renderer2d.Camera2D;
import graphics.renderer2d.CameraController;
import graphics.renderer2d.SettleCamera;
import math.Vector2D;

import java.util.List;

/** Test headless della camera dell'assestamento: si allarga su chi vola via, non stringe, torna com'era. */
public class SettleCameraTest {

    private static final double DT = 1.0 / 120.0;
    private static final Vector2D HIT = new Vector2D(1500, 600);

    public static void runAllTests() {
        testFlyingAwayStaysInView();
        testNeverTightens();
        testZoomLimit();
        testNothingToFollow();
        testZoomComesBack();
        testReleased();
        testReleasedBeforeSettlingDoesNotCount();
        System.out.println("TUTTI I TEST SETTLECAMERA PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static final class Scene {
        final Camera2D cam = new Camera2D(1500, 600, 1.5);
        final CameraController ctrl = new CameraController(this.cam, 1280, 720, new CameraSettings(10.0, 2.0, 1.15, 900.0, 2.5, 40));
        final SettleCamera s;

        Scene() {
            this.ctrl.setWorldBounds(3840, 1080);
            this.ctrl.setTargetZoom(1.5);
            this.ctrl.moveTo(1500, 600);
            this.s = new SettleCamera(this.ctrl, 1280, 720);
        }

        void step(boolean bSettling, Vector2D vHit, Vector2D... lFlying) {
            this.s.update(bSettling, vHit, List.of(lFlying));
            this.ctrl.update(DT);
        }

        void inView(Vector2D v, String mWhat) {
            Vector2D p = this.cam.worldToScreen(v.getX(), v.getY(), 1280, 720);
            LogTest.assertTrue(p.getX() >= 0 && p.getX() <= 1280 && p.getY() >= 0 && p.getY() <= 720, mWhat + " fuori vista: " + p.getX() + ", " + p.getY());
        }
    }

    private static void testFlyingAwayStaysInView() {
        for (double fSpeed : new double[] {300, 700, 1100}) flyAway(fSpeed);
    }

    private static void flyAway(double fSpeed) {
        Scene c = new Scene();
        Vector2D v = null;
        for (double t = 0; t < Math.min(2, 1200 / fSpeed); t += DT) {
            v = new Vector2D(1500 + fSpeed * t, 600 - 400 * t + 200 * t * t);
            c.step(true, HIT, v, SettleCamera.ahead(v, new Vector2D(fSpeed, 400 * t - 400)));
            c.inView(v, "chi vola a t=" + t);
            c.inView(HIT, "punto colpito a t=" + t);
        }
        if (fSpeed > 300) LogTest.assertTrue(c.ctrl.targetZoom() < 1.0, "si e' allargata: " + c.ctrl.targetZoom());
        for (int i = 0; i < 120; i++) c.step(true, HIT, v);
        Vector2D p = c.cam.worldToScreen(v.getX(), v.getY(), 1280, 720);
        LogTest.assertTrue(p.getX() <= 1280 - 60 + 1, "col bordo di 60 px: " + p.getX());
    }

    private static void testNeverTightens() {
        Scene c = new Scene();
        c.step(true, HIT, new Vector2D(2900, 600));
        double z = c.ctrl.targetZoom();
        c.step(true, HIT, new Vector2D(1600, 600));
        c.step(true, HIT);
        MathUtilsTest.assertNear(c.ctrl.targetZoom(), z, 1e-12, "chi torna vicino non la stringe");
    }

    private static void testZoomLimit() {
        Scene c = new Scene();
        for (int i = 0; i < 240; i++) c.step(true, new Vector2D(0, 0), new Vector2D(9000, 5000));
        MathUtilsTest.assertNear(c.ctrl.targetZoom(), c.ctrl.minZoom(), 1e-12, "mai sotto la mappa intera");
        LogTest.assertTrue(Double.isFinite(c.cam.getPosition().getX()), "posizione valida");
    }

    private static void testNothingToFollow() {
        Scene c = new Scene();
        for (int i = 0; i < 60; i++) c.step(true, null);
        MathUtilsTest.assertNear(c.ctrl.targetPosition().getX(), 1500, 1e-9, "ferma");
        MathUtilsTest.assertNear(c.ctrl.targetZoom(), 1.5, 1e-12, "stesso zoom");
        c.step(false, HIT, new Vector2D(3000, 600));
        MathUtilsTest.assertNear(c.ctrl.targetZoom(), 1.5, 1e-12, "fuori dall'assestamento non fa nulla");
    }

    private static void testZoomComesBack() {
        Scene c = new Scene();
        c.step(true, HIT, new Vector2D(2900, 600));
        c.step(false, HIT);
        LogTest.assertTrue(c.ctrl.targetZoom() < 1, "resta larga nella pausa");
        c.s.turnPassed();
        MathUtilsTest.assertNear(c.ctrl.targetZoom(), 1.5, 1e-12, "turno nuovo: zoom di prima");
        c.ctrl.setTargetZoom(1.2);
        c.s.turnPassed();
        MathUtilsTest.assertNear(c.ctrl.targetZoom(), 1.2, 1e-12, "senza assestamento lo zoom non cambia");
    }

    private static void testReleased() {
        Scene c = new Scene();
        c.step(true, HIT, new Vector2D(2500, 600));
        c.s.release();
        c.ctrl.moveTo(800, 500);
        double z = c.ctrl.targetZoom();
        c.step(true, HIT, new Vector2D(3500, 600));
        MathUtilsTest.assertNear(c.ctrl.targetPosition().getX(), 800, 1e-9, "spostata a mano: resta al giocatore");
        MathUtilsTest.assertNear(c.ctrl.targetZoom(), z, 1e-12, "anche lo zoom");
        c.s.turnPassed();
        MathUtilsTest.assertNear(c.ctrl.targetZoom(), 1.5, 1e-12, "al turno dopo torna lo zoom di prima");
        c.ctrl.moveTo(1500, 600);
        c.step(true, HIT, new Vector2D(2900, 600));
        LogTest.assertTrue(c.ctrl.targetZoom() < 1, "e segue di nuovo");
        c.s.release();
        c.ctrl.setTargetZoom(0.7);
        c.s.turnPassed();
        MathUtilsTest.assertNear(c.ctrl.targetZoom(), 0.7, 1e-12, "zoom scelto a mano: resta quello");
    }

    private static void testReleasedBeforeSettlingDoesNotCount() {
        Scene c = new Scene();
        c.step(false, null);
        c.s.release();
        c.step(true, HIT, new Vector2D(2900, 600));
        LogTest.assertTrue(c.ctrl.targetZoom() < 1, "mossa durante il turno: l'assestamento si segue lo stesso");
    }
}
