package math.shape;

import math.Vector2D;
import math.common.Scalable;

public class AABB extends Shape implements Scalable {

    // Caratteristiche protected della classe:
    protected Vector2D vCenter;
    protected Vector2D vHalfExtents;
    protected Vector2D vExtents;

    // Cache risultati per funzioni specifiche:
    protected Vector2D vMin;
    protected Vector2D vMax;

    protected Vector2D vTopLeft;
    protected Vector2D vTopRight;
    protected Vector2D vBottomLeft;
    protected Vector2D vBottomRight;


    /** Costruttore della classe. */
    public AABB(Vector2D vCenter, double fWidth, double fHeight) {
        super(ShapeType.AABB);
        this.vCenter = new Vector2D(vCenter);
        this.vExtents = new Vector2D(fWidth, fHeight);
        this.vHalfExtents = this.vExtents.scale( 0.5 );
        // Inizializzo i valori:
        this.vMin = new Vector2D();
        this.vMax = new Vector2D();
        // Inizializzo i vertici:
        this.vTopLeft = new Vector2D();
        this.vTopRight = new Vector2D();
        this.vBottomLeft = new Vector2D();
        this.vBottomRight = new Vector2D();
        // Aggiorno i valori sulla base del centro:
        this.onUpdateCache();
    }

    /** Cache dei valori. */
    private void onUpdateCache() {
        double fCenterX = vCenter.getX();
        double fCenterY = vCenter.getY();
        double fHalfExtentX = vHalfExtents.getX();
        double fHalfExtentY = vHalfExtents.getY();

        // Settiamo i minimi:
        this.vMin.set(fCenterX - fHalfExtentX, fCenterY - fHalfExtentY);
        this.vMax.set(fCenterX + fHalfExtentX, fCenterY + fHalfExtentY);
        // Settiamo gli angoli:
        this.vTopLeft.set(fCenterX - fHalfExtentX, fCenterY + fHalfExtentY);
        this.vTopRight.set(fCenterX + fHalfExtentX, fCenterY + fHalfExtentY);
        this.vBottomLeft.set(fCenterX - fHalfExtentX, fCenterY - fHalfExtentY);
        this.vBottomRight.set(fCenterX + fHalfExtentX, fCenterY - fHalfExtentY);
    }

    @Override
    public void setCenter(Vector2D vCenter) {
        this.vCenter.set(vCenter);
        this.onUpdateCache();
    }

    /** Settiamo la extends. */
    public void setSize(double fWidth, double fHeight) {
        this.vExtents.set(fWidth, fHeight);
        this.vHalfExtents.set(this.vExtents.getX() * 0.5, this.vExtents.getY() * 0.5);
        this.onUpdateCache();
    }

    @Override
    public void scale(double fFactor) {
        setSize(this.vExtents.getX() * fFactor, this.vExtents.getY() * fFactor);
    }

    @Override
    public Vector2D getCenter() {
        return this.vCenter;
    }

    /** Preleviamo l'half extents. */
    public Vector2D getHalfExtents() {
        return this.vHalfExtents;
    }

    /** Prelevo la width. */
    public double getWidth() {
        return this.vExtents.getX();
    }

    /** Prelevo la height. */
    public double getHeight() {
        return this.vExtents.getY();
    }

    /** Metodo che calcola il min del box. */
    public Vector2D getMin() {
        return this.vMin;
    }

    /** Metodo per calcolare il max del box. */
    public Vector2D getMax() {
        return this.vMax;
    }

    /** Quattro vertici per il ray tracing per LATO. [TopLeft]
     * @return angolo in alto a sinistra. READ-ONLY: non modificare il vettore restituito.
     * */
    public Vector2D getTopLeft() {
        return this.vTopLeft;
    }

    /** Quattro vertici per il ray tracing per LATO. [TopRight]
     * @return angolo in alto a destra. READ-ONLY: non modificare il vettore restituito.
     */
    public Vector2D getTopRight() {
        return this.vTopRight;
    }

    /** Quattro vertici per il ray tracing per LATO. [BottomLeft]
     * @return angolo in basso a sinistra. READ-ONLY: non modificare il vettore restituito.
     */
    public Vector2D getBottomLeft() {
        return this.vBottomLeft;
    }

    /** Quattro vertici per il ray tracing per LATO. [BottomRight]
     * @return angolo in basso a destra. READ-ONLY: non modificare il vettore restituito.
     */
    public Vector2D getBottomRight() {
        return this.vBottomRight;
    }

    /** Restituisco il bounding box di una bounding box. */
    @Override
    public AABB getBoundingBox() {
        return this;
    }
}
