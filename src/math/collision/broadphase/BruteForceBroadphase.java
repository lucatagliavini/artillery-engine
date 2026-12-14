package math.collision.broadphase;

import math.collision.query.OverlapUtils;
import math.shape.AABB;
import math.shape.Shape;

import java.util.List;

public class BruteForceBroadphase implements BroadphaseDetector {

    @Override
    public void update(List<Shape> mShapes) {
        // Brute Force non mantiene strutture dati interne:
        // nessun aggiornamento necessario.
    }

    @Override
    public void computePairs(List<Shape> mShapes, List<CollisionPair> mPairsOut) {
        mPairsOut.clear();
        int nShapes = mShapes.size();

        // Testiamo ogni coppia una sola volta: j parte da i+1
        // per evitare duplicati (A,B) e (B,A):
        for (int i = 0; i < nShapes - 1; i++) {
            Shape mShapeA = mShapes.get(i);
            AABB mAABBA  = mShapeA.getBoundingBox();

            for (int j = i + 1; j < nShapes; j++) {
                Shape mShapeB = mShapes.get(j);
                AABB  mAABBB  = mShapeB.getBoundingBox();

                if (OverlapUtils.aabbVsAABB(mAABBA, mAABBB)) {
                    mPairsOut.add(new CollisionPair(mShapeA, mShapeB));
                }
            }
        }
    }

    @Override
    public String getName() {
        return "BruteForce";
    }
}
