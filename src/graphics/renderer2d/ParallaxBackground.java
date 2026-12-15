package graphics.renderer2d;

import graphics.Texture;
import math.Vector2D;

/**********************************************************************************************
 * Sfondo lontano: un'immagine indipendente dallo zoom, disegnata in coordinate virtuali con
 * proporzioni intatte e un po' piu' grande della vista; il margine scorre con la camera.
 */
public final class ParallaxBackground {

    /** Ingrandimento minimo oltre la vista: garantisce scorrimento su entrambi gli assi. */
    private static final double OVERSCAN = 1.1;

    /** Rettangolo di destinazione in coordinate virtuali. */
    public record Placement(double x, double y, double w, double h) {
    }

    private final Texture mImage;
    private final double fViewW;
    private final double fViewH;
    private final double fWorldW;
    private final double fWorldH;


    public ParallaxBackground(Texture mImage, double fViewW, double fViewH, double fWorldW, double fWorldH) {
        this.mImage = mImage;
        this.fViewW = fViewW;
        this.fViewH = fViewH;
        this.fWorldW = fWorldW;
        this.fWorldH = fWorldH;
    }

    /** Posizione dell'immagine con la camera centrata in (x, y) di mondo: copre sempre tutta la vista. */
    public Placement placement(double fCamX, double fCamY) {
        double fScale = OVERSCAN * Math.max(this.fViewW / this.mImage.getWidth(), this.fViewH / this.mImage.getHeight());
        double w = this.mImage.getWidth() * fScale, h = this.mImage.getHeight() * fScale;
        return new Placement(
                -(w - this.fViewW) * fraction(fCamX, this.fWorldW),
                -(h - this.fViewH) * fraction(fCamY, this.fWorldH), w, h);
    }

    /** Da chiamare prima di applicare la camera. */
    public void draw(Renderer2D r, Camera2D mCamera) {
        Vector2D vPos = mCamera.getPosition();
        Placement p = this.placement(vPos.getX(), vPos.getY());
        r.setImageSmoothing(true);
        r.drawTexture(this.mImage, p.x(), p.y(), p.w(), p.h());
        r.setImageSmoothing(false);
    }

    private static double fraction(double fPos, double fSize) {
        return Math.max(0.0, Math.min(1.0, fPos / fSize));
    }
}
