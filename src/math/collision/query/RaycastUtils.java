package math.collision.query;

import math.MathUtils;
import math.Vector2D;
import math.collision.manifold.CollisionManifold;
import math.collision.manifold.CollisionPoint;
import math.shape.AABB;
import math.shape.Polygon;

/**
 * Implementiamo:
 * --------------
 * RAGGIO vs : Cerchio, Segmento, AABB, Poligono
 *
 */
public class RaycastUtils {

    // Allocazioni statiche per evitare delle riallocazioni:
    private static final Vector2D sSideStart = new Vector2D();
    private static final Vector2D sSideEnd = new Vector2D();
    private static final CollisionManifold sTempManifold = new CollisionManifold();


    /** Intersezione di un raggio con "SLAB" due lastre una orizzontale e una verticale, modellate come AABB. */
    public static int intersectionRayWithAABB(Vector2D vOrigin, Vector2D vDirection, AABB mAABB, CollisionManifold mManifold) {
        // Controllo consistenza parametro:
        if (mManifold == null) {
            throw new IllegalArgumentException("CollisionManifold deve essere pre-allocato!");
        }
        mManifold.clear();

        // Prelevo le dimensioni che mi intressano:
        Vector2D vMin = mAABB.getMin();
        Vector2D vMax = mAABB.getMax();

        double tMin = 0.0;
        double tMax = Double.MAX_VALUE;

        // SLAB1: Asse X
        double fDirX = vDirection.getX();
        if (Math.abs(fDirX) <= MathUtils.ZERO) {
            // Raggio parallelo all'asse Y: L'origine deve essere dentro la lastra X
            if (vOrigin.getX() < vMin.getX() || vOrigin.getX() > vMax.getX()) {
                return 0;
            }
        }
        else {
            double t1 = (vMin.getX() - vOrigin.getX()) / fDirX;
            double t2 = (vMax.getX() - vOrigin.getX()) / fDirX;
            // Swap perché siamo invertiti:
            if (t1 > t2) {
                double tmp = t1;
                t1 = t2;
                t2 = tmp;
            }
            tMin = Math.max(tMin, t1);
            tMax = Math.min(tMax, t2);
            // Non ho collisione qua:
            if ( tMin > tMax ) return 0;
        }

        // SLAB2: Asse Y:
        double fDirY = vDirection.getY();
        if (Math.abs(fDirY) <= MathUtils.ZERO) {
            // Raggio parallelo all'asse X: l'Origine deve essere dietro la lastra Y
            if (vOrigin.getY() < vMin.getY() || vOrigin.getY() > vMax.getY()) {
                return 0;
            }
        }
        else {
            double t1 = (vMin.getY() - vOrigin.getY()) / fDirY;
            double t2 = (vMax.getY() - vOrigin.getY()) / fDirY;
            // Swap perché siamo invertiti:
            if (t1 > t2) {
                double tmp = t1;
                t1 = t2;
                t2 = tmp;
            }
            tMin = Math.max(tMin, t1);
            tMax = Math.min(tMax, t2);
            // Non ho collisione qua:
            if ( tMin > tMax ) return 0;
        }

        // Casi di intersezione:
        // Se tMax < 0.0 Allora l'AABB e' DIETRO il raggio:
        if ( tMax < 0.0 ) return 0;

        // Punto di entrata (se tMin >= 0.0, altrimenti l'origine e' dietro l'AABB):
        if (tMin >= 0.0) {
            mManifold.addPoint( vOrigin.add(vDirection.scale(tMin)), tMin );
        }
        // Punto di uscita:
        mManifold.addPoint( vOrigin.add(vDirection.scale(tMax)), tMax );
        // Restituisco:
        return mManifold.getCount();
    }

    /** Intersezione di raggio con POLYGON.
     * ATTENZIONE: Non Thread Safe! Perché usiamo metodi che usano VARIABILI STATICHE!!!
     * */
    public static int intersectionRayWithPolygon(Vector2D vOrigin, Vector2D vDirection, Polygon mPolygon, CollisionManifold mManifold) {
        // Controllo consistenza parametro:
        if (mManifold == null) {
            throw new IllegalArgumentException("CollisionManifold deve essere pre-allocato!");
        }
        mManifold.clear();

        // Gestitsco il poligono:
        int nSides = mPolygon.getVertexCount();
        for (int i=0; i<nSides; i++) {
            // Prelevo il side, e anziché restituirlo lo inserisco in questi vettori:
            mPolygon.getSide(i, sSideStart, sSideEnd);
            int hits = intersectionRayWithSegment(vOrigin, vDirection, sSideStart, sSideEnd, sTempManifold);
            if (hits > 0) {
                CollisionPoint cp = sTempManifold.getPoint(0);
                mManifold.addPoint( cp.getPoint(), cp.getDepth() );
            }
        }

        // Ordiniamo per distanza:
        mManifold.sortByDepth();
        return mManifold.getCount();
    }

    /** Check intersezione tra RAGGIO vs CIRCLE */
    public static int intersectionRayWithCircle(Vector2D vOrigin, Vector2D vDirection, Vector2D vCenter, double fRadius, CollisionManifold mManifold) {
        // Controllo consistenza parametro:
        if (mManifold == null) {
            throw new IllegalArgumentException("CollisionManifold deve essere pre-allocato!");
        }
        mManifold.clear();

        // Vettore di origine dal centro del cerchio:
        Vector2D vOrigin2Center = vOrigin.sub( vCenter );
        Vector2D vDirNormalized = vDirection.normalize();

        // Coefficienti per la quadratic:
        double a = vDirNormalized.length2();
        double b = 2.0 * vOrigin2Center.dot( vDirNormalized );
        double c = vOrigin2Center.length2() - (fRadius * fRadius);

        // Risolvo la quadratic:
        double[] mRoots = new double[2];
        int numRoots = MathUtils.solveQuadratic(a, b, c, mRoots);

        // No solutions, no collision:
        if (numRoots == 0) {
            return 0;
        }

        // Possiamo avere una o due soluzioni: 1 = Tangente, 2 = Incidente (secante)
        for (int i = 0; i < numRoots; ++i) {
            double t = mRoots[i];
            // t >= 0.0 : Intersezioni dietro il raggio escluse.
            if (t >= 0.0) {
                Vector2D vPoint = vOrigin.add(vDirection.scale(t));
                mManifold.addPoint( vPoint, t );
            }
        }
        // Scrivo le soluzioni:
        return mManifold.getCount();
    }

    /** Check intersezione RAGGIO vs SEGMENTO */
    public static int intersectionRayWithSegment(Vector2D vOrigin, Vector2D vDirection, Vector2D q1, Vector2D q2, CollisionManifold mManifold) {
        if (mManifold == null) {
            throw new IllegalArgumentException("CollisionManifold deve essere pre-allocato!");
        }
        mManifold.clear();

        // Direzione del segmento:
        Vector2D vSegDir = q2.sub(q1);

        // Cross product 2D tra le due direzioni:
        double fDet = Vector2D.cross(vDirection, vSegDir);

        // Caso parallelo o coincidente: (nessuna intersezione)
        if (Math.abs(fDet) <= MathUtils.ZERO) {
            return 0;
        }

        // Vettore da vOrigin a q1:
        Vector2D vFromOriginToQ1 = q1.sub(vOrigin);

        // Regola di Cramer:
        // t: parametro sul raggio     -> vincolo t >= 0.0 (nessun limite superiore)
        // u: parametro sul segmento   -> vincolo u in [0.0, 1.0]
        double t = Vector2D.cross(vFromOriginToQ1, vSegDir) / fDet;
        double u = Vector2D.cross(vFromOriginToQ1, vDirection) / fDet;

        if (t >= 0.0 && u >= 0.0 && u <= 1.0) {
            Vector2D vPoint = vOrigin.add(vDirection.scale(t));
            mManifold.addPoint(vPoint, t);
            return mManifold.getCount();
        }
        // In caso non abbiamo collisione:
        return 0;
    }
}
