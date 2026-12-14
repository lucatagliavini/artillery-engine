package math.collision;

import math.MathUtils;
import math.Vector2D;
import math.collision.manifold.CollisionManifold;

public class CollisionUtils {

    /** Intersezione di un segmento con un altro segmento. */
    public static int intersectionSegmentWithSegment(Vector2D p1, Vector2D p2, Vector2D q1, Vector2D q2, CollisionManifold mManifold) {
        if (mManifold == null) {
            throw new IllegalArgumentException("CollisionManifold deve essere pre-allocato!");
        }
        mManifold.clear();

        // Direzione dei sue segimenti:
        Vector2D vDir1 = p2.sub(p1);
        Vector2D vDir2 = q2.sub(q1);

        // Cross product 2D tra le due direzioni:
        double fDet = Vector2D.cross(vDir1, vDir2);

        // Caso parallelo o coincidente: (nessuna intersezione)
        if (Math.abs( fDet ) <= MathUtils.ZERO) {
            return 0;
        }

        // Vettore da p1 a q1:
        Vector2D vFromP1toQ1 = q1.sub(p1);

        // Regola di CRAMER per trovare t e u (servono per intersezioni)
        double t = Vector2D.cross(vFromP1toQ1, vDir2) / fDet;
        double u = Vector2D.cross(vFromP1toQ1, vDir1) / fDet;

        // Intersezione valida solo se entrambi i parametri sono [0, 1]:
        // se t è fuori range, il punto cade fuori dal segmento 1
        // se u è fuori range, il punto cade fuori dal segmento 2
        if ( t >= 0.0 && t <= 1.0 && u >= 0.0 && u <= 1.0 ) {
            Vector2D vPoint = p1.add( vDir1.scale(t) );
            mManifold.addPoint( vPoint, t );
            return mManifold.getCount();
        }
        // Nessuna intersezione:
        return 0;
    }




    /** Intersezione tra un segmento e un circle.
     * Restituisce il numero di punti di intersezione, e nel parametro passato come vettore
     * inserisce le soluzioni, se ce ne sono.
     *
     * COME TROVIAMO INTERSEZIONE:
     * ---------------------------
     * Intersection point ==>   P(t) = P0 + t * P0 - P1)   per 0.0 <= t <= 1.0
     *
     */
    public static int intersectionSegmentWithCircle(Vector2D v1, Vector2D v2, Vector2D vCenter, double fRadius, CollisionManifold mManifold) {
        // Controllo consistenza parametro:
        if (mManifold == null) {
            throw new IllegalArgumentException("CollisionManifold deve essere pre-allocato!");
        }
        mManifold.clear();
        // Risolviamo equazione di secondo grado:
        Vector2D vSegment = v2.sub(v1);

        // Vettore che va da v1 al centro del cerchio:
        Vector2D vSegmentToCenter = v1.sub( vCenter );

        // Coefficienti dell'equazione quadratica: a*t^2 + b*t + cc = 0
        // dove t [0.0, 1.0] individua un punto sul segmento: P(t) = v1 + t * (v2 - v1)
        double a = vSegment.length2();
        double b = 2.0 * vSegmentToCenter.dot( vSegment );
        double cc = vSegmentToCenter.length2() - (fRadius * fRadius);

        // Risolvo equazione di secondo grado:
        double[] mRoots = new double[2];
        int numRoots = MathUtils.solveQuadratic(a, b, cc, mRoots);

        // Caso 1 : No intersection:
        if (numRoots == 0) {
            // Nessuna soluzione:
            return 0;
        }

        // Altri casi da 1 a 2 soluzioni a seconda se segmento tangente o meno:
        for (int i = 0; i < numRoots; ++i) {
            double t = mRoots[i];
            if ( t >= 0.0 && t <= 1.0 ) {
                Vector2D vPoint = v1.add(vSegment.scale(t));
                mManifold.addPoint( vPoint, t );
            }
        }
        // Restituisco numero di soluzioni trovate:
        return mManifold.getCount();
    }

}
