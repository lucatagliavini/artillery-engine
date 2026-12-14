package math.collision.narrowphase;

import math.Vector2D;
import math.collision.manifold.CollisionManifold;
import math.shape.AABB;

public class AABBvsAABB {

    /** Verifico la collisione tra due AABBvsAABB. */
    public static boolean collide(AABB mAABB_A, AABB mAABB_B, CollisionManifold mManifold) {
        if (mManifold == null) {
            throw new IllegalArgumentException("CollisionManifold deve essere pre-allocato!");
        }
        mManifold.clear();

        // Estraggo le informazioni:
        Vector2D vCenterA = mAABB_A.getCenter();
        Vector2D vCenterB = mAABB_B.getCenter();
        Vector2D vHalfA = mAABB_A.getHalfExtents();
        Vector2D vHalfB = mAABB_B.getHalfExtents();

        // Distanza tra i centri su ogni asse:
        double dx = vCenterB.getX() - vCenterA.getX();
        double dy = vCenterB.getY() - vCenterA.getY();

        // Sovrapposizioni di ogni asse:
        double fOverlapX = (vHalfA.getX() + vHalfB.getX()) - Math.abs( dx );
        double fOverlapY = (vHalfA.getY() + vHalfB.getY()) - Math.abs( dy );

        // Separazione su almeno un asse: nessuna collisione (SAT)
        if ( fOverlapX <= 0.0 || fOverlapY <= 0.0 ) {
            return false;
        }

        // La normale punta lungo l'asse di minor compenetrazione: (MTV)
        double fNormalX;
        double fNormalY;
        double fDepth;

        if ( fOverlapX < fOverlapY ) {
            // Separazione minima su ASSE X:
            fDepth = fOverlapX;
            fNormalX = dx < 0.0 ? -1.0 : 1.0;
            fNormalY = 0.0;
        }
        else {
            // Separazione minima su ASSE Y:
            fDepth = fOverlapY;
            fNormalX = 0.0;
            fNormalY = dy < 0.0 ? -1.0 : 1.0;
        }

        // Punto di contatto: centro di A spostato verso B di halfA lungo la normale:
        double fContactX = vCenterA.getX() + fNormalX * vHalfA.getX();
        double fContactY = vCenterA.getY() + fNormalY * vHalfA.getY();

        // Settiamo manifold:
        mManifold.setNormal( fNormalX, fNormalY );
        mManifold.addPoint( fContactX, fContactY, fDepth );
        return true;
    }

}
