package math.collision.query;

import math.Vector2D;
import math.shape.AABB;
import math.shape.Circle;
import math.shape.Polygon;

public class OverlapUtils {

    // --------------------------------------------------------
    // PUNTO IN CERCHIO
    // --------------------------------------------------------

    /**
     * Verifica se un punto è dentro un cerchio.
     * @return true se il punto è dentro o sul bordo del cerchio.
     */
    public static boolean pointInCircle(Vector2D vPoint, Circle mCircle) {
        double dx = vPoint.getX() - mCircle.getCenter().getX();
        double dy = vPoint.getY() - mCircle.getCenter().getY();
        double fRadiusSqr = mCircle.getRadius() * mCircle.getRadius();
        return (dx * dx + dy * dy) <= fRadiusSqr;
    }

    // --------------------------------------------------------
    // PUNTO IN AABB
    // --------------------------------------------------------

    /**
     * Verifica se un punto è dentro un AABB.
     * @return true se il punto è dentro o sul bordo dell'AABB.
     */
    public static boolean pointInAABB(Vector2D vPoint, AABB mAABB) {
        Vector2D vMin = mAABB.getMin();
        Vector2D vMax = mAABB.getMax();
        return vPoint.getX() >= vMin.getX() && vPoint.getX() <= vMax.getX()
                && vPoint.getY() >= vMin.getY() && vPoint.getY() <= vMax.getY();
    }

    // --------------------------------------------------------
    // PUNTO IN POLIGONO CONVESSO
    // --------------------------------------------------------

    /**
     * Verifica se un punto è dentro un poligono convesso.
     * Funziona solo per poligoni convessi con winding order Clockwise e Y verso il basso.
     * Per ogni lato verifica che il punto sia a destra della direzione del lato.
     * @return true se il punto è dentro o sul bordo del poligono.
     */
    public static boolean pointInPolygon(Vector2D vPoint, Polygon mPolygon) {
        int nVertices = mPolygon.getVertexCount();

        for (int i = 0; i < nVertices; i++) {
            Vector2D vA = mPolygon.getVertex(i);
            Vector2D vB = mPolygon.getVertex((i + 1) % nVertices);

            // Vettore del lato A→B:
            double fEdgeX = vB.getX() - vA.getX();
            double fEdgeY = vB.getY() - vA.getY();

            // Vettore dal vertice A al punto:
            double fToPointX = vPoint.getX() - vA.getX();
            double fToPointY = vPoint.getY() - vA.getY();

            // Cross product 2D: se negativo il punto è a sinistra del lato → fuori
            // Con CW e Y verso il basso, il punto deve dare cross >= 0 per tutti i lati:
            double fCross = fEdgeX * fToPointY - fEdgeY * fToPointX;
            if (fCross < 0.0) {
                return false;
            }
        }
        return true;
    }

    /** Test di sovrapposizione sull'asse X */
    public static boolean aabbOverlapOnX(AABB mAABBA, AABB mAABBB) {
        return mAABBA.getMax().getX() >= mAABBB.getMin().getX()
                && mAABBB.getMax().getX() >= mAABBA.getMin().getX();
    }

    /** Test di sovrapposizione sull'asse Y */
    public static boolean aabbOverlapOnY(AABB mAABBA, AABB mAABBB) {
        return mAABBA.getMax().getY() >= mAABBB.getMin().getY()
                && mAABBB.getMax().getY() >= mAABBA.getMin().getY();
    }

    /**
     * Test di sovrapposizione tra due AABB.
     * Separazione su almeno un asse = nessuna sovrapposizione.
     */
    public static boolean aabbVsAABB(AABB mAABBA, AABB mAABBB) {
        return aabbOverlapOnX(mAABBA, mAABBB) && aabbOverlapOnY(mAABBA, mAABBB);
    }
}