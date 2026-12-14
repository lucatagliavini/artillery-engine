package math.collision.manifold;

import math.Vector2D;

public class CollisionPoint implements Comparable<CollisionPoint> {

    // Costruisco un valore che comprenda punto e profondita':
    protected Vector2D vPoint;
    protected double fDepth;


    /** Costruttore vuoto per preallocazione nel manifold. */
    public CollisionPoint() {
        this.vPoint = new Vector2D();
        this.fDepth = 0.0;
    }

    /** Nel costruttore restituisco entrambi i valori. */
    public CollisionPoint(Vector2D vPoint, double fDepth) {
        this.vPoint = vPoint;
        this.fDepth = fDepth;
    }

    /** Overloaded method per evitare allocazioni temporanee. */
    public void setPoint(double px, double py) {
        this.vPoint.set(px, py);
    }

    /** Settiamo il punto proveniente dal parametro. */
    public void setPoint(Vector2D vOther) {
        this.setPoint(vOther.getX(), vOther.getY());
    }

    /** Settiamo la depth. */
    public void setDepth(double fDepth) {
        this.fDepth = fDepth;
    }

    /** Recupero il punto. */
    public Vector2D getPoint() {
        return this.vPoint;
    }

    /** Recupero la profondita': */
    public double getDepth() {
        return this.fDepth;
    }

    /** Serve questo metodo per cercare di comparare queste classi. */
    @Override
    public int compareTo(CollisionPoint mObject) {
        // Cerco la corrispondenza:
        return Double.compare(this.fDepth, mObject.fDepth);
    }
}
