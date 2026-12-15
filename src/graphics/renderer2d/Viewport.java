package graphics.renderer2d;

import math.Vector2D;

/**************************************************************************
 * Viewport con scaling FIT: mappa la risoluzione virtuale (fissa) sulla
 * finestra reale con una scala uniforme e bande nere di centratura.
 *
 *   scala   = min(finestraW / virtW, finestraH / virtH)
 *   offsetX = (finestraW - virtW * scala) / 2
 *   offsetY = (finestraH - virtH * scala) / 2
 *
 * Pura matematica: nessuna dipendenza JavaFX.
 */
public final class Viewport {

    /** Tolleranza sugli errori di arrotondamento nei bordi a pixel interi. */
    private static final double EDGE_EPS = 1e-6;

    private final int nVirtualWidth;
    private final int nVirtualHeight;
    private double fScale = 1.0;
    private double fOffsetX = 0.0;
    private double fOffsetY = 0.0;


    /** La finestra iniziale coincide con la risoluzione virtuale (scala 1, offset 0). */
    public Viewport(int nVirtualWidth, int nVirtualHeight) {
        if (nVirtualWidth <= 0 || nVirtualHeight <= 0) {
            throw new IllegalArgumentException("Risoluzione virtuale non valida: " + nVirtualWidth + "x" + nVirtualHeight);
        }
        this.nVirtualWidth = nVirtualWidth;
        this.nVirtualHeight = nVirtualHeight;
    }

    /** Ricalcola scala e offset; dimensioni non positive (finestra minimizzata) vengono ignorate. */
    public void resize(double fWindowWidth, double fWindowHeight) {
        if (!(fWindowWidth > 0) || !(fWindowHeight > 0)) return;
        this.fScale = Math.min(fWindowWidth / this.nVirtualWidth, fWindowHeight / this.nVirtualHeight);
        this.fOffsetX = (fWindowWidth - this.nVirtualWidth * this.fScale) / 2.0;
        this.fOffsetY = (fWindowHeight - this.nVirtualHeight * this.fScale) / 2.0;
    }

    /** Finestra -> virtuale, clampato all'area di gioco (le bande nere finiscono sul bordo). */
    public Vector2D windowToVirtual(double fWindowX, double fWindowY) {
        double fX = (fWindowX - this.fOffsetX) / this.fScale;
        double fY = (fWindowY - this.fOffsetY) / this.fScale;
        return new Vector2D(
                Math.max(0.0, Math.min(fX, Math.nextDown((double) this.nVirtualWidth))),
                Math.max(0.0, Math.min(fY, Math.nextDown((double) this.nVirtualHeight))));
    }

    /** Virtuale -> finestra. */
    public Vector2D virtualToWindow(double fVirtualX, double fVirtualY) {
        return new Vector2D(
                this.fOffsetX + fVirtualX * this.fScale,
                this.fOffsetY + fVirtualY * this.fScale);
    }

    /** True se il punto della finestra cade nell'area di gioco (non nelle bande). */
    public boolean isInsideGameArea(double fWindowX, double fWindowY) {
        return fWindowX >= this.fOffsetX && fWindowX <= this.fOffsetX + this.nVirtualWidth * this.fScale
                && fWindowY >= this.fOffsetY && fWindowY <= this.fOffsetY + this.nVirtualHeight * this.fScale;
    }

    /** Primo pixel di finestra tutto dentro l'area di gioco, da sinistra. */
    public int innerLeft() {
        return (int) Math.ceil(this.fOffsetX - EDGE_EPS);
    }

    /** Fine (esclusa) dei pixel di finestra tutti dentro l'area di gioco, a destra. */
    public int innerRight() {
        return (int) Math.floor(this.fOffsetX + this.nVirtualWidth * this.fScale + EDGE_EPS);
    }

    /** Come innerLeft, dall'alto. */
    public int innerTop() {
        return (int) Math.ceil(this.fOffsetY - EDGE_EPS);
    }

    /** Come innerRight, in basso. */
    public int innerBottom() {
        return (int) Math.floor(this.fOffsetY + this.nVirtualHeight * this.fScale + EDGE_EPS);
    }

    public double getScale() {
        return this.fScale;
    }

    public double getOffsetX() {
        return this.fOffsetX;
    }

    public double getOffsetY() {
        return this.fOffsetY;
    }

    public int getVirtualWidth() {
        return this.nVirtualWidth;
    }

    public int getVirtualHeight() {
        return this.nVirtualHeight;
    }
}
