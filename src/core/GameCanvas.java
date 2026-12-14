package core;

import graphics.Texture;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;

/**********************************************************************
 * Impostiamo il CANVAS:
 * ---------------------
 *
 * Il Canvas crea anche una Immagine BUFFERED (WritableImage) da cui
 * possiamo usare i pixel per poter disegnarci sopra qualcosa.
 *
 *
 */
public class GameCanvas extends Canvas {

    // Salvo una WritableImage che mi servirà ridimensionare:
    protected WritableImage mWritableImage;
    protected PixelWriter mPixelWriter;

    // Metto anche la texture del Canvas:
    protected Texture mTexture;

    // Il GraphicContext:
    protected GraphicsContext mGC;


    /** Costruisco il Canvas. */
    public GameCanvas() {
        this.mTexture = new Texture(Settings.CANVAS_WIDTH, Settings.CANVAS_HEIGHT);
        this.mWritableImage = new WritableImage(this.mTexture.getWidth(), this.mTexture.getHeight());
        this.mPixelWriter = this.mWritableImage.getPixelWriter();
        // Inizializzo:
        this.mGC = this.getGraphicsContext2D();
        this.mGC.setImageSmoothing(false);
    }


    /** Metodo per eseguire il clear del canvas. */
    public void clearCanvas() {
        this.mTexture.clear();
    }


    /** Eseguo il render del gioco.
     * Pixel buffer deprecato — Renderer2D.begin() gestisce il clear del frame.
     * Il GC riceve le chiamate di disegno direttamente dai GameState.
     */
    public void onRender() {
        // Intenzionalmente vuoto.
    }

    /** Prelevo la texture. */
    public Texture getTexture() {
        return this.mTexture;
    }

    /** Prelevo il GraphicsContext per il rendering immediate-mode (Renderer2D). */
    public GraphicsContext getGraphicsContext() {
        return this.mGC;
    }
}
