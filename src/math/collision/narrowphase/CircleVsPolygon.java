package math.collision.narrowphase;

import math.MathUtils;
import math.Vector2D;
import math.collision.manifold.CollisionManifold;
import math.shape.Circle;
import math.shape.Polygon;

public class CircleVsPolygon {

    public static boolean collide(Circle mCircle, Polygon mPolygon, CollisionManifold mManifold) {
        if (mManifold == null) {
            throw new IllegalArgumentException("CollisionManifold deve essere pre-allocato!");
        }
        mManifold.clear();

        Vector2D vCenter = mCircle.getCenter();
        double fRadius   = mCircle.getRadius();
        int nVertices    = mPolygon.getVertexCount();

        // Teniamo traccia dell'asse con minore sovrapposizione (MTV):
        double fMinOverlap = Double.MAX_VALUE;
        double fMtvNormalX = 0.0;
        double fMtvNormalY = 0.0;

        // --------------------------------------------------------
        // PASSO 1: Test sulle normali dei lati del poligono
        // --------------------------------------------------------
        for (int i = 0; i < nVertices; i++) {
            double fAxisX = mPolygon.getNormal(i).getX();
            double fAxisY = mPolygon.getNormal(i).getY();

            // Proiezione del poligono sull'asse:
            double fPolyMin = Double.MAX_VALUE;
            double fPolyMax = -Double.MAX_VALUE;
            for (int j = 0; j < nVertices; j++) {
                double fProjection = mPolygon.getVertex(j).getX() * fAxisX
                        + mPolygon.getVertex(j).getY() * fAxisY;
                fPolyMin = Math.min(fPolyMin, fProjection);
                fPolyMax = Math.max(fPolyMax, fProjection);
            }

            // Proiezione del cerchio sull'asse:
            double fCircleCenter = vCenter.getX() * fAxisX + vCenter.getY() * fAxisY;
            double fCircleMin    = fCircleCenter - fRadius;
            double fCircleMax    = fCircleCenter + fRadius;

            // Calcolo sovrapposizione:
            double fOverlap = Math.min(fPolyMax, fCircleMax) - Math.max(fPolyMin, fCircleMin);

            // Separazione trovata: nessuna collisione
            if (fOverlap <= 0.0) {
                return false;
            }

            // Aggiorniamo MTV se questa è la sovrapposizione minore:
            if (fOverlap < fMinOverlap) {
                fMinOverlap = fOverlap;
                fMtvNormalX = fAxisX;
                fMtvNormalY = fAxisY;
            }
        }

        // --------------------------------------------------------
        // PASSO 2: Trova il vertice più vicino al centro del cerchio
        // --------------------------------------------------------
        double fMinDistSquared = Double.MAX_VALUE;
        double fClosestX = 0.0;
        double fClosestY = 0.0;

        for (int i = 0; i < nVertices; i++) {
            double vx = mPolygon.getVertex(i).getX();
            double vy = mPolygon.getVertex(i).getY();
            double ddx = vCenter.getX() - vx;
            double ddy = vCenter.getY() - vy;
            double fDistSquared = ddx * ddx + ddy * ddy;
            if (fDistSquared < fMinDistSquared) {
                fMinDistSquared = fDistSquared;
                fClosestX = vx;
                fClosestY = vy;
            }
        }

        // --------------------------------------------------------
        // PASSO 3: Test sull'asse vertice più vicino → centro cerchio
        // --------------------------------------------------------
        double fAxisX = vCenter.getX() - fClosestX;
        double fAxisY = vCenter.getY() - fClosestY;
        double fAxisLen = Math.sqrt(fAxisX * fAxisX + fAxisY * fAxisY);

        // Se il centro coincide con il vertice usiamo una normale arbitraria:
        if (fAxisLen > MathUtils.ZERO) {
            fAxisX /= fAxisLen;
            fAxisY /= fAxisLen;
        } else {
            fAxisX = 1.0;
            fAxisY = 0.0;
        }

        // Proiezione del poligono sull'asse vertice→centro:
        double fPolyMin = Double.MAX_VALUE;
        double fPolyMax = -Double.MAX_VALUE;
        for (int j = 0; j < nVertices; j++) {
            double fProjection = mPolygon.getVertex(j).getX() * fAxisX
                    + mPolygon.getVertex(j).getY() * fAxisY;
            fPolyMin = Math.min(fPolyMin, fProjection);
            fPolyMax = Math.max(fPolyMax, fProjection);
        }

        // Proiezione del cerchio:
        double fCircleCenter = vCenter.getX() * fAxisX + vCenter.getY() * fAxisY;
        double fCircleMin    = fCircleCenter - fRadius;
        double fCircleMax    = fCircleCenter + fRadius;

        // Sovrapposizione:
        double fOverlap = Math.min(fPolyMax, fCircleMax) - Math.max(fPolyMin, fCircleMin);
        if (fOverlap <= 0.0) {
            return false;
        }

        if (fOverlap < fMinOverlap) {
            fMinOverlap = fOverlap;
            fMtvNormalX = fAxisX;
            fMtvNormalY = fAxisY;
        }

        // --------------------------------------------------------
        // PASSO 4: Orientamento della normale (deve puntare da poligono a cerchio)
        // --------------------------------------------------------
        Vector2D vPolygonCenter = mPolygon.getCenter();
        double fDirX = vCenter.getX() - vPolygonCenter.getX();
        double fDirY = vCenter.getY() - vPolygonCenter.getY();

        // Se la normale punta nella direzione sbagliata la invertiamo:
        if ((fDirX * fMtvNormalX + fDirY * fMtvNormalY) < 0.0) {
            fMtvNormalX = -fMtvNormalX;
            fMtvNormalY = -fMtvNormalY;
        }

        // --------------------------------------------------------
        // PASSO 5: Punto di contatto e popolamento manifold
        // --------------------------------------------------------
        double fContactX = vCenter.getX() - fMtvNormalX * fRadius;
        double fContactY = vCenter.getY() - fMtvNormalY * fRadius;

        mManifold.setNormal(fMtvNormalX, fMtvNormalY);
        mManifold.addPoint(fContactX, fContactY, fMinOverlap);
        return true;
    }

    /** Ordine inverso: Polygon vs Circle. */
    public static boolean collide(Polygon mPolygon, Circle mCircle, CollisionManifold mManifold) {
        boolean bResult = CircleVsPolygon.collide(mCircle, mPolygon, mManifold);
        if (bResult) mManifold.invertNormal();
        return bResult;
    }

}
