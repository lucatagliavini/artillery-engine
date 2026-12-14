package tests;

import graphics.renderer2d.Viewport;
import inputs.MouseInput;
import math.Vector2D;

/** Test headless di MouseInput (senza Scene): conversione finestra -> virtuale sempre aggiornata. */
public class MouseInputTest {

    public static void runAllTests() {
        testPositionFollowsViewportResize();
        testPressUpdatesPosition();
        testDeltaAccumulates();
        System.out.println("TUTTI I TEST MOUSEINPUT PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    /** Resize/F11 senza muovere il mouse: la posizione virtuale deve usare la nuova scala. */
    private static void testPositionFollowsViewportResize() {
        Viewport mViewport = new Viewport(1280, 720);
        MouseInput mMouse = new MouseInput(null, mViewport);
        mMouse.onPointerMoved(640, 360); // finestra == virtuale (scala 1)
        mViewport.resize(1920, 1200);    // scala 1.5, offsetY 60
        Vector2D vPos = mMouse.getMousePosition();
        MathUtilsTest.assertNear(vPos.getX(), 640.0 / 1.5, 1e-9, "x dopo resize");
        MathUtilsTest.assertNear(vPos.getY(), (360.0 - 60.0) / 1.5, 1e-9, "y dopo resize");
    }

    /** Un click senza movimento precedente aggiorna comunque la posizione. */
    private static void testPressUpdatesPosition() {
        Viewport mViewport = new Viewport(1280, 720);
        MouseInput mMouse = new MouseInput(null, mViewport);
        mMouse.onPointerPressed(javafx.scene.input.MouseButton.PRIMARY, 100, 200);
        Vector2D vPos = mMouse.getMousePosition();
        MathUtilsTest.assertNear(vPos.getX(), 100.0, 1e-9, "x al click");
        MathUtilsTest.assertNear(vPos.getY(), 200.0, 1e-9, "y al click");
        LogTest.assertTrue(MouseInput.MOUSE_BUTTON_PRIMARY.isJustPressed(), "click registrato");
        MouseInput.MOUSE_BUTTON_PRIMARY.onReleased();
        MouseInput.MOUSE_BUTTON_PRIMARY.onUpdate(0.0);
    }

    /** Piu' movimenti nello stesso tick sommano il delta; onUpdate lo azzera. */
    private static void testDeltaAccumulates() {
        MouseInput mMouse = new MouseInput(null, new Viewport(1280, 720));
        mMouse.onPointerMoved(100, 100);
        mMouse.onUpdate(0.0);
        mMouse.onPointerMoved(110, 100);
        mMouse.onPointerMoved(130, 105);
        MathUtilsTest.assertNear(mMouse.getMouseDeltaMove().getX(), 30, 1e-9, "delta x sommato");
        MathUtilsTest.assertNear(mMouse.getMouseDeltaMove().getY(), 5, 1e-9, "delta y sommato");
        mMouse.onUpdate(0.0);
        MathUtilsTest.assertNear(mMouse.getMouseDeltaMove().getX(), 0, 1e-9, "delta azzerato");
    }
}
