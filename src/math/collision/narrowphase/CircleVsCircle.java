package math.collision.narrowphase;

import math.MathUtils;
import math.Vector2D;
import math.collision.manifold.CollisionManifold;
import math.shape.Circle;

public class CircleVsCircle {

    /** Collisione tra due cerchi.
     * Popoliamo il Manifold con punto di contatto, normale e depth se c'é collisione.
     * @return true se i cerchi si sovrappongono.
     */
    public static boolean collide(Circle mCircleA, Circle mCircleB, CollisionManifold mManifold) {
        if (mManifold == null) {
            throw new IllegalArgumentException("CollisionManifold deve essere pre-allocato!");
        }
        mManifold.clear();

        // Vettore dal centro di A al centro di B:
        Vector2D vCenterA = mCircleA.getCenter();
        Vector2D vCenterB = mCircleB.getCenter();

        double dx = vCenterB.getX() - vCenterA.getX();
        double dy = vCenterB.getY() - vCenterA.getY();

        double fDistSquared     = dx * dx + dy * dy;
        double fRadiusSum       = mCircleA.getRadius() + mCircleB.getRadius();
        double fRadiusSumSquared = fRadiusSum * fRadiusSum;

        // Confronto tra i quadrati per evitare una radice quadrata:
        if (fDistSquared > fRadiusSumSquared) {
            return false;
        }

        // Ora calcoliamo la distanza vera:
        double fDistance = Math.sqrt(fDistSquared);

        // Normale: dal centro di A verso il centro di B:
        // Se i cerchi sono concentrici, seguiamo una normale arbitraria:
        double fNormalX;
        double fNormalY;
        if ( fDistance <= MathUtils.ZERO ) {
            // Arbitraria:
            fNormalX = 1.0;
            fNormalY = 0.0;
        }
        else {
            fNormalX = dx / fDistance;
            fNormalY = dy / fDistance;
        }

        // Quanto si compenetrano ?
        double fDepth = fRadiusSum - fDistance;

        // Punto di contatto:
        double fContactX = vCenterA.getX() + fNormalX * mCircleA.getRadius();
        double fContactY = vCenterA.getY() + fNormalY * mCircleA.getRadius();

        // Popolazione manifold:
        mManifold.setNormal( fNormalX, fNormalY );
        mManifold.addPoint( fContactX, fContactY, fDepth );
        return true;
    }
}
