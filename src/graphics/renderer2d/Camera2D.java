package graphics.renderer2d;

import javafx.scene.canvas.GraphicsContext;
import math.Vector2D;

/**************************************************************************
 * Camera mondo 2D. Calcola la trasformazione da world space a screen space
 * e la applica al GraphicsContext.
 */
public class Camera2D {

    protected static final double MIN_ZOOM = 0.01;

    // Centro del mondo inquadrato (pixel mondo):
    protected Vector2D vPosition;
    // Fattore di scala (1.0 = nessuno zoom):
    protected double fZoom;
    // Rotazione in radianti:
    protected double fAngle;


    /** Camera in posizione (0,0), zoom 1.0, angolo 0.0. */
    public Camera2D() {
        this(0.0, 0.0, 1.0);
    }

    /** Camera in posizione data, zoom 1.0, angolo 0.0. */
    public Camera2D(double x, double y) {
        this(x, y, 1.0);
    }

    /** Camera in posizione e zoom dati, angolo 0.0. */
    public Camera2D(double x, double y, double zoom) {
        this.vPosition = new Vector2D(x, y);
        this.setZoom(zoom);
        this.fAngle = 0.0;
    }


    /** Settiamo la posizione della camera nel mondo. */
    public void setPosition(double x, double y) {
        this.vPosition.set(x, y);
    }

    /** Settiamo lo zoom, clampato a MIN_ZOOM. */
    public void setZoom(double zoom) {
        this.fZoom = Math.max(zoom, MIN_ZOOM);
    }

    /** Settiamo l'angolo di rotazione in radianti. */
    public void setAngle(double angleRadians) {
        this.fAngle = angleRadians;
    }

    /** Muove la camera nel mondo. */
    public void translate(double dx, double dy) {
        this.vPosition.set(this.vPosition.getX() + dx, this.vPosition.getY() + dy);
    }

    /** Moltiplica lo zoom attuale per un fattore. */
    public void zoom(double factor) {
        this.setZoom(this.fZoom * factor);
    }

    /** Prelevo la posizione della camera. */
    public Vector2D getPosition() {
        return this.vPosition;
    }

    /** Prelevo lo zoom attuale. */
    public double getZoom() {
        return this.fZoom;
    }

    /** Prelevo l'angolo attuale in radianti. */
    public double getAngle() {
        return this.fAngle;
    }

    /** Mondo -> schermo (stessa trasformazione di applyTransform): s = c + zoom * R(angolo) * (w - pos). */
    public Vector2D worldToScreen(double fWorldX, double fWorldY, double viewportW, double viewportH) {
        double fDx = fWorldX - this.vPosition.getX();
        double fDy = fWorldY - this.vPosition.getY();
        double fCos = Math.cos(this.fAngle);
        double fSin = Math.sin(this.fAngle);
        return new Vector2D(
                viewportW / 2.0 + this.fZoom * (fDx * fCos - fDy * fSin),
                viewportH / 2.0 + this.fZoom * (fDx * fSin + fDy * fCos));
    }

    /** Schermo -> mondo (inversa di worldToScreen): w = pos + R(-angolo) * (s - c) / zoom. */
    public Vector2D screenToWorld(double fScreenX, double fScreenY, double viewportW, double viewportH) {
        double fDx = (fScreenX - viewportW / 2.0) / this.fZoom;
        double fDy = (fScreenY - viewportH / 2.0) / this.fZoom;
        double fCos = Math.cos(this.fAngle);
        double fSin = Math.sin(this.fAngle);
        return new Vector2D(
                this.vPosition.getX() + fDx * fCos + fDy * fSin,
                this.vPosition.getY() - fDx * fSin + fDy * fCos);
    }

    /** Applica la trasformazione mondo→schermo al GraphicsContext. */
    public void applyTransform(GraphicsContext gc, double viewportW, double viewportH) {
        gc.translate(viewportW / 2.0, viewportH / 2.0);
        gc.scale(this.fZoom, this.fZoom);
        gc.rotate(Math.toDegrees(this.fAngle));
        gc.translate(-this.vPosition.getX(), -this.vPosition.getY());
    }
}
