package core;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;

/**********************************************************************
 * Canvas di gioco: superficie JavaFX su cui disegna Renderer2D
 * (immediate-mode). Nessun pixel buffer interno.
 */
public class GameCanvas extends Canvas {

    // Il GraphicContext:
    protected GraphicsContext mGC;


    /** Costruisco il Canvas. */
    public GameCanvas() {
        this.mGC = this.getGraphicsContext2D();
        // Grafica dipinta, non pixel art: immagini sempre filtrate quando sono scalate o ruotate.
        this.mGC.setImageSmoothing(true);
    }

    /** Prelevo il GraphicsContext per il rendering immediate-mode (Renderer2D). */
    public GraphicsContext getGraphicsContext() {
        return this.mGC;
    }
}
