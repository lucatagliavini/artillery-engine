package math.collision.narrowphase;

import math.Vector2D;
import math.collision.manifold.CollisionManifold;
import math.shape.AABB;
import math.shape.Polygon;

public class AABBVsPolygon {

    public static boolean collide(AABB mAABB, Polygon mPolygon, CollisionManifold mManifold) {
        if (mManifold == null) {
            throw new IllegalArgumentException("CollisionManifold deve essere pre-allocato!");
        }
        mManifold.clear();

        Vector2D vAABBCenter = mAABB.getCenter();
        Vector2D vHalf       = mAABB.getHalfExtents();
        int nVertices        = mPolygon.getVertexCount();

        // MTV tracking:
        double fMinOverlap = Double.MAX_VALUE;
        double fMtvNormalX = 0.0;
        double fMtvNormalY = 0.0;

        // --------------------------------------------------------
        // PASSO 1: Test sui 2 assi dell'AABB (X e Y)
        // --------------------------------------------------------
        double[] fAxesX = { 1.0, 0.0 };
        double[] fAxesY = { 0.0, 1.0 };

        for (int i = 0; i < 2; i++) {
            double fAxisX = fAxesX[i];
            double fAxisY = fAxesY[i];

            // Proiezione AABB — usa halfExtents, più efficiente dei 4 vertici:
            double fAABBCenter     = vAABBCenter.getX() * fAxisX + vAABBCenter.getY() * fAxisY;
            double fAABBProjection = Math.abs(fAxisX) * vHalf.getX() + Math.abs(fAxisY) * vHalf.getY();
            double fAABBMin        = fAABBCenter - fAABBProjection;
            double fAABBMax        = fAABBCenter + fAABBProjection;

            // Proiezione poligono:
            double fPolyMin = Double.MAX_VALUE;
            double fPolyMax = -Double.MAX_VALUE;
            for (int j = 0; j < nVertices; j++) {
                double fProjection = mPolygon.getVertex(j).getX() * fAxisX
                        + mPolygon.getVertex(j).getY() * fAxisY;
                fPolyMin = Math.min(fPolyMin, fProjection);
                fPolyMax = Math.max(fPolyMax, fProjection);
            }

            // Sovrapposizione:
            double fOverlap = Math.min(fAABBMax, fPolyMax) - Math.max(fAABBMin, fPolyMin);
            if (fOverlap <= 0.0) {
                return false;
            }

            if (fOverlap < fMinOverlap) {
                fMinOverlap = fOverlap;
                fMtvNormalX = fAxisX;
                fMtvNormalY = fAxisY;
            }
        }

        // --------------------------------------------------------
        // PASSO 2: Test sulle normali del poligono
        // --------------------------------------------------------
        for (int i = 0; i < nVertices; i++) {
            double fAxisX = mPolygon.getNormal(i).getX();
            double fAxisY = mPolygon.getNormal(i).getY();

            // Proiezione AABB:
            double fAABBCenter     = vAABBCenter.getX() * fAxisX + vAABBCenter.getY() * fAxisY;
            double fAABBProjection = Math.abs(fAxisX) * vHalf.getX() + Math.abs(fAxisY) * vHalf.getY();
            double fAABBMin        = fAABBCenter - fAABBProjection;
            double fAABBMax        = fAABBCenter + fAABBProjection;

            // Proiezione poligono:
            double fPolyMin = Double.MAX_VALUE;
            double fPolyMax = -Double.MAX_VALUE;
            for (int j = 0; j < nVertices; j++) {
                double fProjection = mPolygon.getVertex(j).getX() * fAxisX
                        + mPolygon.getVertex(j).getY() * fAxisY;
                fPolyMin = Math.min(fPolyMin, fProjection);
                fPolyMax = Math.max(fPolyMax, fProjection);
            }

            // Sovrapposizione:
            double fOverlap = Math.min(fAABBMax, fPolyMax) - Math.max(fAABBMin, fPolyMin);
            if (fOverlap <= 0.0) {
                return false;
            }

            if (fOverlap < fMinOverlap) {
                fMinOverlap = fOverlap;
                fMtvNormalX = fAxisX;
                fMtvNormalY = fAxisY;
            }
        }

        // --------------------------------------------------------
        // PASSO 3: Orientamento della normale (da AABB verso poligono)
        // --------------------------------------------------------
        Vector2D vPolygonCenter = mPolygon.getCenter();
        double fDirX = vPolygonCenter.getX() - vAABBCenter.getX();
        double fDirY = vPolygonCenter.getY() - vAABBCenter.getY();

        if ((fDirX * fMtvNormalX + fDirY * fMtvNormalY) < 0.0) {
            fMtvNormalX = -fMtvNormalX;
            fMtvNormalY = -fMtvNormalY;
        }

        // --------------------------------------------------------
        // PASSO 4: Punto di contatto e popolamento manifold
        // --------------------------------------------------------
        // Punto di contatto: vertice del poligono più vicino al centro dell'AABB:
        double fMinDistSqr  = Double.MAX_VALUE;
        double fContactX    = 0.0;
        double fContactY    = 0.0;

        for (int i = 0; i < nVertices; i++) {
            double vx  = mPolygon.getVertex(i).getX();
            double vy  = mPolygon.getVertex(i).getY();
            double ddx = vAABBCenter.getX() - vx;
            double ddy = vAABBCenter.getY() - vy;
            double fDistSqr = ddx * ddx + ddy * ddy;
            if (fDistSqr < fMinDistSqr) {
                fMinDistSqr = fDistSqr;
                fContactX   = vx;
                fContactY   = vy;
            }
        }

        mManifold.setNormal(fMtvNormalX, fMtvNormalY);
        mManifold.addPoint(fContactX, fContactY, fMinOverlap);
        return true;
    }

    /** Ordine inverso: Polygon vs AABB. */
    public static boolean collide(Polygon mPolygon, AABB mAABB, CollisionManifold mManifold) {
        boolean bResult = AABBVsPolygon.collide(mAABB, mPolygon, mManifold);
        if (bResult) mManifold.invertNormal();
        return bResult;
    }
}