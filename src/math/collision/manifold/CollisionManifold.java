package math.collision.manifold;

import math.Vector2D;

import java.util.Arrays;

public class CollisionManifold {

    // Massimi punti di intersezione:
    public static final int MAX_POINTS = 2;

    // Punti e numero punti:
    protected final CollisionPoint[] mPoints;
    protected int nNumPoints;

    // Normale della collisione:
    protected Vector2D vNormal;


    /** Costruttore del collision manifold. */
    public CollisionManifold() {
        this.mPoints = new CollisionPoint[MAX_POINTS];
        for (int i = 0; i < MAX_POINTS; i++) {
            this.mPoints[i] = new CollisionPoint();
        }
        // Inizializziamo la normal a zero:
        this.vNormal = new Vector2D();
        this.nNumPoints = 0;
    }

    /** Settiamo la normale senza vettore temporaneo. */
    public void setNormal(double nx, double ny) {
        this.vNormal.set( nx, ny );
    }

    /** Metodo per invertire la normale in place. */
    public void invertNormal() {
        this.vNormal.set( -this.vNormal.getX(), -this.vNormal.getY() );
    }

    /** Settiamo la normale. */
    public void setNormal(Vector2D vNormal) {
        this.vNormal.set( vNormal.getX(), vNormal.getY() );
    }

    /** Reset che serve per stabilire il numero di intersezioni a zero. */
    public void clear() {
        this.nNumPoints = 0;
    }

    /** Numero di punti. */
    public int getCount() {
        return this.nNumPoints;
    }

    /** Preleviamo la normale. */
    public Vector2D getNormal() {
        return this.vNormal;
    }

    /** Metodo pubblico per prelevare il punto. */
    public CollisionPoint getPoint(int index) {
        if ( index < 0 || index >= this.nNumPoints ) {
            throw new IndexOutOfBoundsException("Index: " + index + " out of range, Size: " + this.nNumPoints);
        }
        return this.mPoints[index];
    }

    /** Metodo overloaded per evitare allocazioni temporanee. */
    public void addPoint(double px, double py, double fDepth) {
        if ( this.nNumPoints >= MAX_POINTS ) {
            throw new IllegalStateException("Manifold pieno: " + this.nNumPoints);
        }
        // Recupero il collision point e setto le variabili:
        CollisionPoint mCollisionPoint = this.mPoints[this.nNumPoints];
        mCollisionPoint.setPoint(px, py);
        mCollisionPoint.setDepth(fDepth);
        // Procedo col successivo:
        this.nNumPoints++;
    }

    /** Aggiungiamo un punto. */
    public void addPoint(Vector2D vPoint, double fDepth) {
        this.addPoint(vPoint.getX(), vPoint.getY(), fDepth);
    }

    /** Ordiniamo per tutti i valori i punti a depth crescente (piu' vicino prima) */
    public void sortByDepth() {
        Arrays.sort(this.mPoints, 0, this.nNumPoints);
    }
}
