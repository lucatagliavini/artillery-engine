package tests;

import graphics.renderer2d.Renderer2D;
import graphics.renderer2d.Viewport;
import javafx.scene.canvas.Canvas;

/** Test di Renderer2D su Canvas (creabile senza avviare il toolkit JavaFX). */
public class Renderer2DTest {

    public static void runAllTests() {
        testFrameRecoversAfterAbortedFrame();
        testEndInFinallyWithUnbalancedPush();
        testUpdateTextureRegion();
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

    /** Solo il rettangolo indicato viene ricopiato nell'immagine in cache. */
    private static void testUpdateTextureRegion() {
        Canvas mCanvas = new Canvas(64, 64);
        Renderer2D mRenderer = new Renderer2D(mCanvas.getGraphicsContext2D(), new Viewport(64, 64));
        graphics.Texture mTex = new graphics.Texture(8, 8);
        mTex.clear(0xFFFF0000);
        mRenderer.begin(0xFF000000);
        mRenderer.drawTexture(mTex, 0, 0);
        mRenderer.end();
        mTex.setPixel(2, 2, 0xFF0000FF);
        mTex.setPixel(6, 6, 0xFF0000FF);
        mRenderer.updateTextureRegion(mTex, 2, 2, 2, 2);
        javafx.scene.image.PixelReader mReader = mRenderer.getCachedImage(mTex).getPixelReader();
        LogTest.assertEquals(0xFF0000FF, mReader.getArgb(2, 2), "pixel nella regione aggiornato");
        LogTest.assertEquals(0xFFFF0000, mReader.getArgb(6, 6), "pixel fuori regione invariato");
        mRenderer.updateTextureRegion(mTex, -5, -5, 3, 3);
        mRenderer.updateTextureRegion(new graphics.Texture(4, 4), 0, 0, 4, 4);
    }
}
