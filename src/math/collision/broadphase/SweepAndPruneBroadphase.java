package math.collision.broadphase;

import math.collision.query.OverlapUtils;
import math.shape.AABB;
import math.shape.Shape;

import java.util.ArrayList;
import java.util.List;

public class SweepAndPruneBroadphase implements BroadphaseDetector {

    // Endpoint interno: rappresenta il MIN o MAX di una Shape sull'asse X:
    private static class Endpoint {
        Shape mShape;
        double  fValue;
        boolean bIsMin;

        Endpoint(Shape mShape, double fValue, boolean bIsMin) {
            this.mShape  = mShape;
            this.fValue  = fValue;
            this.bIsMin  = bIsMin;
        }
    }

    // Lista degli endpoint ordinata per fValue:
    private final List<Endpoint> mEndpoints = new ArrayList<>();

    // --------------------------------------------------------
    // UPDATE: aggiorna i valori degli endpoint e riordina
    // --------------------------------------------------------
    @Override
    public void update(List<Shape> mShapes) {
        // Prima chiamata o cambio di Shape nel mondo: ricostruiamo da zero
        if (mEndpoints.size() != mShapes.size() * 2) {
            mEndpoints.clear();
            for (Shape mShape : mShapes) {
                AABB mAABB = mShape.getBoundingBox();
                mEndpoints.add(new Endpoint(mShape, mAABB.getMin().getX(), true));
                mEndpoints.add(new Endpoint(mShape, mAABB.getMax().getX(), false));
            }
        } else {
            // Aggiorniamo solo i valori — la lista è già popolata:
            int nIndex = 0;
            for (Shape mShape : mShapes) {
                AABB mAABB = mShape.getBoundingBox();
                mEndpoints.get(nIndex++).fValue = mAABB.getMin().getX();
                mEndpoints.get(nIndex++).fValue = mAABB.getMax().getX();
            }
        }

        // Insertion sort: efficiente su liste quasi ordinate (O(N) caso medio):
        for (int i = 1; i < mEndpoints.size(); i++) {
            Endpoint ep = mEndpoints.get(i);
            int j = i - 1;
            while (j >= 0 && mEndpoints.get(j).fValue > ep.fValue) {
                mEndpoints.set(j + 1, mEndpoints.get(j));
                j--;
            }
            mEndpoints.set(j + 1, ep);
        }
    }

    // --------------------------------------------------------
    // COMPUTE PAIRS: sweep sull'asse X + test asse Y
    // --------------------------------------------------------
    @Override
    public void computePairs(List<Shape> mShapes, List<CollisionPair> mPairsOut) {
        mPairsOut.clear();

        // Set delle Shape attive: MIN incontrato, MAX non ancora:
        List<Shape> mActive = new ArrayList<>();

        for (Endpoint ep : mEndpoints) {
            if (ep.bIsMin) {
                // Incontro il MIN di una Shape: la testo contro tutte le attive
                // L'asse X è già garantito sovrapporsi per costruzione dello sweep:
                for (Shape mOtherShape : mActive) {
                    // Test sull'asse Y:
                    if (OverlapUtils.aabbOverlapOnY(ep.mShape.getBoundingBox(), mOtherShape.getBoundingBox())) {
                        mPairsOut.add(new CollisionPair(ep.mShape, mOtherShape));
                    }
                }
                // Aggiungo la Shape alle attive:
                mActive.add(ep.mShape);
            } else {
                // Incontro il MAX: rimuovo la Shape dalle attive:
                mActive.remove(ep.mShape);
            }
        }
    }

    @Override
    public String getName() {
        return "SweepAndPrune";
    }
}
