package math.shape;

import math.MathUtils;
import math.Vector2D;
import math.common.Rotatable;
import math.common.Scalable;

public class Polygon extends Shape implements Rotatable, Scalable {

    // Forse non serve dimensione massima se passiamo vertices:
    protected final Vector2D[] mVertices;
    protected final int nNumVertices;

    // Caratterizzazione della shape:
    protected final Vector2D vCentroid;
    protected final Vector2D[] mNormals;
    protected final Vector2D[] mSideDirections;

    // Bounding BOX:
    protected AABB mBoundingBox;


    /**
     * Costruttore della SHAPE.
     */
    public Polygon(Vector2D[] mVertices) {
        super(ShapeType.POLYGON);
        if (mVertices == null || mVertices.length < 3) {
            throw new IllegalArgumentException("Polygon must have at least 3 vertices");
        }
        // Inizializziamo:
        this.nNumVertices       = mVertices.length;
        this.mVertices          = new Vector2D[this.nNumVertices];
        this.mNormals           = new Vector2D[this.nNumVertices];
        this.mSideDirections    = new Vector2D[this.nNumVertices];
        this.vCentroid          = new Vector2D();
        // Pre allocazione e copia:
        for (int i=0; i<this.nNumVertices; i++) {
            this.mVertices[i]       = mVertices[i].copy();
            this.mNormals[i]        = new Vector2D();
            this.mSideDirections[i] = new Vector2D();
        }
        // Calcolo iniziale AABB (aggiornata nella cache):
        this.mBoundingBox = new AABB(new Vector2D(), 0, 0);
        // Inizializzazione cache:
        this.onUpdateCache();
    }


    /** Inizializzazione cache. */
    private void onUpdateCache() {
        double fCenterX = 0.0;
        double fCenterY = 0.0;
        // Minimo e Maxximo:
        double fMinX = Double.MAX_VALUE;
        double fMinY = Double.MAX_VALUE;
        double fMaxX = -Double.MAX_VALUE;
        double fMaxY = -Double.MAX_VALUE;

        // Gestione Vertici:
        for (int i=0; i<this.nNumVertices; i++) {
            // Vettori:
            Vector2D vCurr =  this.mVertices[i];
            Vector2D vNext =  this.mVertices[(i+1) % this.nNumVertices];

            // Accumuliamo per Centoride:
            fCenterX += vCurr.getX();
            fCenterY += vCurr.getY();

            // Gestiamo minimi e massimi:
            fMinX = Math.min(fMinX, vCurr.getX());
            fMinY = Math.min(fMinY, vCurr.getY());
            fMaxX = Math.max(fMaxX, vCurr.getX());
            fMaxY = Math.max(fMaxY, vCurr.getY());

            // Direzione SIDE e NORMALE:
            Vector2D vSide = vNext.sub(vCurr).normalize();
            this.mSideDirections[i].set(vSide);
            this.mNormals[i].set(vSide.perp());
        }

        // Setup CENTROIDE E BBOX:
        double fRecNumVertices = 1.0 / this.nNumVertices;
        this.vCentroid.set(fCenterX * fRecNumVertices, fCenterY * fRecNumVertices);

        // BoundingBOX:
        this.mBoundingBox.setCenter( this.vCentroid );
        this.mBoundingBox.setSize( fMaxX - fMinX, fMaxY - fMinY );
    }

    /** Trasliamo tutti i punti quando si trasla il centroide. */
    @Override
    public void setCenter(Vector2D vCenter) {
        // Cerco di evitare allocazioni:
        double dx = vCenter.getX() - this.vCentroid.getX();
        double dy = vCenter.getY() - this.vCentroid.getY();
        // Aggiorno tutti i vertici:
        for (int i=0; i<this.nNumVertices; i++) {
            Vector2D vVertex =  this.mVertices[i];
            vVertex.set( vVertex.getX() + dx, vVertex.getY() + dy );
        }
        // Aggiorno la cache:
        this.onUpdateCache();
    }

    @Override
    public void scale(double fFactor) {
        // Scala ogni vertice rispetto al centroide:
        double cx = this.vCentroid.getX();
        double cy = this.vCentroid.getY();
        for (int i = 0; i < this.nNumVertices; i++) {
            double dx = this.mVertices[i].getX() - cx;
            double dy = this.mVertices[i].getY() - cy;
            this.mVertices[i].set(cx + dx * fFactor, cy + dy * fFactor);
        }
        this.onUpdateCache();
    }

    /** Rotazione del poligono attorno al suo centroide. */
    @Override
    public void rotate(double fAngle) {
        // Delega al metodo esistente che ruota attorno al centroide:
        this.rotate(this.vCentroid, fAngle);
    }

    @Override
    public void rotateAround(Vector2D vPivot, double fAngle) {
        // Già implementato come rotate(Vector2D, double):
        this.rotate(vPivot, fAngle);
    }

    /** Rotazione del poligono attorno ad un punto specifico. */
    public void rotate(Vector2D vPivot, double fAngle) {
        double fCos = MathUtils.cos( fAngle );
        double fSin = MathUtils.sin( fAngle );

        double fCenterX = vPivot.getX();
        double fCenterY = vPivot.getY();

        // Ruotiamo ogni vertice:
        for (int i=0; i<this.nNumVertices; i++) {
            Vector2D vRotated = Vector2D.rotate(this.mVertices[i], fCenterX, fCenterY, fCos, fSin);
            this.mVertices[i].set(vRotated);
        }
        // Aggiorniamo la cache:
        this.onUpdateCache();
    }

    /** Centroide. */
    @Override
    public Vector2D getCenter() {
        return this.vCentroid;
    }

    /** Restituisco il vertex count. */
    public int getVertexCount() {
        return this.nNumVertices;
    }

    /** Restituisco il vertice i-esimo. */
    public Vector2D getVertex(int index) {
        return this.mVertices[index];
    }

    /** Restituisco la normale i-esima. */
    public Vector2D getNormal(int index) {
        return this.mNormals[index];
    }

    /** Restituisco la side direction. */
    public Vector2D getSideDirection(int index) {
        return this.mSideDirections[index];
    }

    /** Scrive gli estremi del lato i-esimo nei vettori di output pre-allocati. */
    public void getSide(int index, Vector2D v1Out, Vector2D v2Out) {
        v1Out.set(this.mVertices[index]);
        v2Out.set(this.mVertices[(index + 1) % this.nNumVertices]);
    }

    /** Bounding box. */
    @Override
    public AABB getBoundingBox() {
        return this.mBoundingBox;
    }
}
