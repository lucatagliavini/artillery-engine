package math.collision.broadphase;

import math.shape.Shape;

public class CollisionPair {

    // Le due shape candidate alla collisione:
    public final Shape mShapeA;
    public final Shape mShapeB;

    public CollisionPair(Shape mShapeA, Shape mShapeB) {
        this.mShapeA = mShapeA;
        this.mShapeB = mShapeB;
    }

    /**
     * Due coppie sono uguali se contengono le stesse Shape
     * indipendentemente dall'ordine: (A,B) == (B,A).
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof CollisionPair)) return false;
        CollisionPair other = (CollisionPair) obj;
        return (this.mShapeA == other.mShapeA && this.mShapeB == other.mShapeB)
                || (this.mShapeA == other.mShapeB && this.mShapeB == other.mShapeA);
    }

    @Override
    public int hashCode() {
        // Ordine-indipendente: usiamo XOR che è commutativo
        return System.identityHashCode(mShapeA) ^ System.identityHashCode(mShapeB);
    }

    @Override
    public String toString() {
        return "CollisionPair[" + mShapeA.getType() + " vs " + mShapeB.getType() + "]";
    }
}
