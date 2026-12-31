package tests;

import core.config.CameraSettings;
import graphics.renderer2d.Camera2D;
import graphics.renderer2d.CameraController;
import graphics.renderer2d.IntroCamera;
import math.Vector2D;

import java.util.List;

/** Test headless della camera della presentazione: squadra, giro della mappa, ritorno su chi gioca. */
public class IntroCameraTest {

    private static final double DT = 1.0 / 120.0;
    private static final List<Vector2D> TEAM = List.of(new Vector2D(1500, 600), new Vector2D(1700, 500), new Vector2D(1800, 700));
    private static final Vector2D ACTIVE = new Vector2D(1500, 600);

    public static void runAllTests() {
        testWholeTour();
        testWideTeamFits();
        testNarrowMap();
        testSkip();
        System.out.println("TUTTI I TEST INTROCAMERA PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static CameraController controller(Camera2D mCamera, double fMapWidth) {
        CameraController c = new CameraController(mCamera, 1280, 720, new CameraSettings(10.0, 2.0, 1.15, 900.0, 2.5, 40));
        c.setWorldBounds(fMapWidth, 1080);
        return c;
    }

    private static void testWholeTour() {
        Camera2D mCamera = new Camera2D(1920, 540, 1.0);
        CameraController c = controller(mCamera, 3840);
        IntroCamera i = new IntroCamera(c, TEAM, ACTIVE, 3840, 1280, 720);
        double fLeft = Double.MAX_VALUE, fRight = 0, t = 0, fLast = mCamera.getPosition().getX();
        boolean bDone = false;
        for (; !bDone && t < 20; t += DT) {
            bDone = i.step(DT);
            c.update(DT);
            double x = mCamera.getPosition().getX();
            if (Math.abs(t - 1.4) < DT / 2) {
                MathUtilsTest.assertNear(mCamera.getZoom(), 1.5, 0.01, "zoom sulla squadra");
                MathUtilsTest.assertNear(x, 1650, 2, "squadra al centro (x)");
                MathUtilsTest.assertNear(mCamera.getPosition().getY(), 600, 2, "squadra al centro (y)");
            }
            LogTest.assertTrue(Math.abs(x - fLast) < 60, "nessuno scatto a t=" + t + ": " + (x - fLast));
            fLast = x;
            fLeft = Math.min(fLeft, x);
            fRight = Math.max(fRight, x);
        }
        MathUtilsTest.assertNear(t, 5.8, 0.05, "durata");
        MathUtilsTest.assertNear(fLeft, 640, 15, "tocca il lato sinistro");
        MathUtilsTest.assertNear(fRight, 3200, 15, "tocca il lato destro");
        MathUtilsTest.assertNear(c.targetPosition().getX(), ACTIVE.getX(), 1e-6, "obiettivo su chi gioca");
        MathUtilsTest.assertNear(mCamera.getPosition().getX(), ACTIVE.getX(), 40, "arrivata su chi gioca");
        MathUtilsTest.assertNear(mCamera.getZoom(), 1, 0.01, "zoom normale");
    }

    /** Una squadra sparsa entra tutta: lo zoom scende. */
    private static void testWideTeamFits() {
        Camera2D mCamera = new Camera2D(1920, 540, 1.0);
        CameraController c = controller(mCamera, 3840);
        List<Vector2D> l = List.of(new Vector2D(1200, 600), new Vector2D(2600, 600));
        IntroCamera i = new IntroCamera(c, l, l.getFirst(), 3840, 1280, 720);
        for (int k = 0; k < 160; k++) {
            i.step(DT);
            c.update(DT);
        }
        for (Vector2D v : l) {
            LogTest.assertTrue(Math.abs(v.getX() - mCamera.getPosition().getX()) * mCamera.getZoom() < 640, "in vista: " + v.getX());
        }
    }

    /** Mappa larga come la vista: niente da scorrere, nessun valore strano. */
    private static void testNarrowMap() {
        Camera2D mCamera = new Camera2D(640, 540, 1.0);
        CameraController c = controller(mCamera, 1280);
        IntroCamera i = new IntroCamera(c, List.of(new Vector2D(640, 500)), new Vector2D(640, 500), 1280, 1280, 720);
        for (double t = 0; t < 5.9; t += DT) {
            i.step(DT);
            c.update(DT);
            LogTest.assertTrue(Double.isFinite(mCamera.getPosition().getX()) && Double.isFinite(mCamera.getZoom()), "valori finiti");
        }
    }

    private static void testSkip() {
        for (double fWhen : new double[] {0, 1, 3, 5.5}) {
            CameraController c = controller(new Camera2D(1920, 540, 1.0), 3840);
            IntroCamera i = new IntroCamera(c, TEAM, ACTIVE, 3840, 1280, 720);
            for (double t = 0; t < fWhen; t += DT) LogTest.assertTrue(!i.step(DT), "non ancora finita a t=" + t);
            i.skip();
            LogTest.assertTrue(i.step(DT), "saltata a " + fWhen + " s: finisce allo step dopo");
            MathUtilsTest.assertNear(c.targetPosition().getX(), ACTIVE.getX(), 1e-6, "su chi gioca");
            MathUtilsTest.assertNear(c.targetZoom(), 1, 1e-12, "zoom normale");
        }
    }
}
