package tests;

import graphics.renderer2d.Renderer2D;
import graphics.renderer2d.Viewport;
import javafx.scene.canvas.Canvas;

/** Test di Renderer2D su Canvas (creabile senza avviare il toolkit JavaFX). */
public class Renderer2DTest {

    public static void runAllTests() {
        testFrameRecoversAfterAbortedFrame();
        testEndInFinallyWithUnbalancedPush();
        System.out.println("TUTTI I TEST RENDERER2D PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    /** Un frame interrotto da un'eccezione (niente end(), push non bilanciato) non deve
     * bloccare i frame successivi: begin() si auto-ripara. */
    private static void testFrameRecoversAfterAbortedFrame() {
        Canvas mCanvas = new Canvas(1280, 720);
        Renderer2D mRenderer = new Renderer2D(mCanvas.getGraphicsContext2D(), new Viewport(1280, 720));
        mRenderer.begin(0xFF000000);
        mRenderer.pushTransform();
        // ... eccezione: end() e popTransform() mai chiamati.
        mRenderer.begin(0xFF000000);
        mRenderer.end();
        mRenderer.begin(0xFF000000);
        mRenderer.end();
    }

    /** end() chiamato in un finally dopo un'eccezione tra push e pop: non deve lanciare
     * (mascherando l'eccezione originale) e deve lasciare il renderer pulito. */
    private static void testEndInFinallyWithUnbalancedPush() {
        Canvas mCanvas = new Canvas(1280, 720);
        Renderer2D mRenderer = new Renderer2D(mCanvas.getGraphicsContext2D(), new Viewport(1280, 720));
        mRenderer.begin(0xFF000000);
        mRenderer.pushTransform();
        mRenderer.end();
        LogTest.assertTrue(mRenderer.isClean(), "renderer pulito dopo end() sbilanciato");
    }
}
