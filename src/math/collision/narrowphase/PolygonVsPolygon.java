package math.collision.narrowphase;

import math.Vector2D;
import math.collision.manifold.CollisionManifold;
import math.shape.Polygon;

public class PolygonVsPolygon {

    public static boolean collide(Polygon mPolygonA, Polygon mPolygonB, CollisionManifold mManifold) {
        if (mManifold == null) {
            throw new IllegalArgumentException("CollisionManifold deve essere pre-allocato!");
        }
        mManifold.clear();

        int nVerticesA = mPolygonA.getVertexCount();
        int nVerticesB = mPolygonB.getVertexCount();

        // MTV tracking:
        double fMinOverlap = Double.MAX_VALUE;
        double fMtvNormalX = 0.0;
        double fMtvNormalY = 0.0;

        // --------------------------------------------------------
        // PASSO 1: Test sulle normali del poligono A
        // --------------------------------------------------------
        for (int i = 0; i < nVerticesA; i++) {
            double fAxisX = mPolygonA.getNormal(i).getX();
            double fAxisY = mPolygonA.getNormal(i).getY();

            // Proiezione poligono A:
            double fMinA = Double.MAX_VALUE;
            double fMaxA = -Double.MAX_VALUE;
            for (int j = 0; j < nVerticesA; j++) {
                double fProj = mPolygonA.getVertex(j).getX() * fAxisX
                        + mPolygonA.getVertex(j).getY() * fAxisY;
                fMinA = Math.min(fMinA, fProj);
                fMaxA = Math.max(fMaxA, fProj);
            }

            // Proiezione poligono B:
            double fMinB = Double.MAX_VALUE;
            double fMaxB = -Double.MAX_VALUE;
            for (int j = 0; j < nVerticesB; j++) {
                double fProj = mPolygonB.getVertex(j).getX() * fAxisX
                        + mPolygonB.getVertex(j).getY() * fAxisY;
                fMinB = Math.min(fMinB, fProj);
                fMaxB = Math.max(fMaxB, fProj);
            }

            // Sovrapposizione:
            double fOverlap = Math.min(fMaxA, fMaxB) - Math.max(fMinA, fMinB);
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
        // PASSO 2: Test sulle normali del poligono B
        // --------------------------------------------------------
        for (int i = 0; i < nVerticesB; i++) {
            double fAxisX = mPolygonB.getNormal(i).getX();
            double fAxisY = mPolygonB.getNormal(i).getY();

            // Proiezione poligono A:
            double fMinA = Double.MAX_VALUE;
            double fMaxA = -Double.MAX_VALUE;
            for (int j = 0; j < nVerticesA; j++) {
                double fProj = mPolygonA.getVertex(j).getX() * fAxisX
                        + mPolygonA.getVertex(j).getY() * fAxisY;
                fMinA = Math.min(fMinA, fProj);
                fMaxA = Math.max(fMaxA, fProj);
            }

            // Proiezione poligono B:
            double fMinB = Double.MAX_VALUE;
            double fMaxB = -Double.MAX_VALUE;
            for (int j = 0; j < nVerticesB; j++) {
                double fProj = mPolygonB.getVertex(j).getX() * fAxisX
                        + mPolygonB.getVertex(j).getY() * fAxisY;
                fMinB = Math.min(fMinB, fProj);
                fMaxB = Math.max(fMaxB, fProj);
            }

            // Sovrapposizione:
            double fOverlap = Math.min(fMaxA, fMaxB) - Math.max(fMinA, fMinB);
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
        // PASSO 3: Orientamento della normale (da A verso B)
        // --------------------------------------------------------
        Vector2D vCenterA = mPolygonA.getCenter();
        Vector2D vCenterB = mPolygonB.getCenter();
        double fDirX = vCenterB.getX() - vCenterA.getX();
        double fDirY = vCenterB.getY() - vCenterA.getY();

        if ((fDirX * fMtvNormalX + fDirY * fMtvNormalY) < 0.0) {
            fMtvNormalX = -fMtvNormalX;
            fMtvNormalY = -fMtvNormalY;
        }

        // --------------------------------------------------------
        // PASSO 4: Vertice di penetrazione più profonda
        // Il vertice di B che penetra di più in A lungo la normale MTV
        // è quello con la proiezione minima lungo la normale stessa.
        // --------------------------------------------------------
        double fMinPenetration = Double.MAX_VALUE;
        double fContactX = 0.0;
        double fContactY = 0.0;

        for (int i = 0; i < nVerticesB; i++) {
            double vx   = mPolygonB.getVertex(i).getX();
            double vy   = mPolygonB.getVertex(i).getY();
            double fProj = vx * fMtvNormalX + vy * fMtvNormalY;
            if (fProj < fMinPenetration) {
                fMinPenetration = fProj;
                fContactX = vx;
                fContactY = vy;
            }
        }

        mManifold.setNormal(fMtvNormalX, fMtvNormalY);
        mManifold.addPoint(fContactX, fContactY, fMinOverlap);
        return true;
    }
}
