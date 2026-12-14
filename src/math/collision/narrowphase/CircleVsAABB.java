package math.collision.narrowphase;

import math.MathUtils;
import math.Vector2D;
import math.collision.manifold.CollisionManifold;
import math.shape.AABB;
import math.shape.Circle;

public class CircleVsAABB {

    /** Verifichiamo la collisione e compenetrazione tra un Circle e un AABB. */
    public static boolean collide(Circle mCircle, AABB mAABB, CollisionManifold mManifold) {
        if (mManifold == null) {
            throw new IllegalArgumentException("CollisionManifold deve essere pre-allocato!");
        }
        mManifold.clear();

        // Estrazione variabili interessanti:
        Vector2D vCenter = mCircle.getCenter();
        Vector2D vMin = mAABB.getMin();
        Vector2D vMax = mAABB.getMax();

        // Punto più vicino sull'AABB al centro del cerchio (clamp):
        double fClosestX = MathUtils.clamp(vCenter.getX(), vMin.getX(), vMax.getX());
        double fClosestY = MathUtils.clamp(vCenter.getY(), vMin.getY(), vMax.getY());

        // Distanza tra il punto più vicino e il centro del cerchio:
        double dx = vCenter.getX() - fClosestX;
        double dy = vCenter.getY() - fClosestY;
        double fDistSquared = dx * dx + dy * dy;
        double fRadius = mCircle.getRadius();

        // Nessuna collisione se la distanza è maggiore del raggio:
        if ( fDistSquared > (fRadius * fRadius) ) {
            return false;
        }
        double fDistance = Math.sqrt(fDistSquared);

        // Caso speciale: il centro del cerchio è dentro l'AABB:
        // fDistance == 0.0, dobbiamo trovare la normale sull'asse di MTV
        double fNormalX;
        double fNormalY;
        double fDepth;

        if ( fDistance <= MathUtils.ZERO ) {
            // Calcoliamo la penetrazione su ogni asse rispetto al centro:
            Vector2D vHalf = mAABB.getHalfExtents();
            Vector2D vCenterB = mAABB.getCenter();
            double fOverlapX = vHalf.getX() - Math.abs( vCenter.getX() - vCenterB.getX() );
            double fOverlapY = vHalf.getY() - Math.abs( vCenter.getY() - vCenterB.getY() );

            if ( fOverlapX < fOverlapY ) {
                fDepth = fOverlapX + fRadius;
                fNormalX = vCenter.getX() < vCenterB.getX() ? -1.0 : 1.0;
                fNormalY = 0.0;
            }
            else {
                fDepth = fOverlapY + fRadius;
                fNormalX = 0.0;
                fNormalY = vCenter.getY() < vCenterB.getY() ? -1.0 : 1.0;
            }
        }
        else {
            // Caso normale: centro FUORI dall'AABB:
            fNormalX = dx / fDistance;
            fNormalY = dy / fDistance;
            fDepth = fRadius - fDistance;
        }

        // Punto di contatto: sul bordo del cerchio nella direzione opposta alla normale:
        double fContactX = vCenter.getX() - fNormalX * fRadius;
        double fContactY = vCenter.getY() - fNormalY * fRadius;

        // Aggiorno il manifold:
        mManifold.setNormal(fNormalX, fNormalY);
        mManifold.addPoint(fContactX, fContactY, fDepth);
        return true;
    }


    /** Verifichiamo la collisione e compenetrazione tra un AABB e un Circle, usando il metodo precedente. */
    public static boolean collide(AABB mAABB, Circle mCircle, CollisionManifold mManifold) {
        boolean bResult = CircleVsAABB.collide(mCircle, mAABB, mManifold);
        // Invertiamo la normale per la collisione:
        if ( bResult ) mManifold.invertNormal();
        return bResult;
    }

}
