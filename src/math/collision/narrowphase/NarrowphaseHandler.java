package math.collision.narrowphase;

import math.collision.manifold.CollisionManifold;
import math.shape.Shape;

@FunctionalInterface
public interface NarrowphaseHandler {
    boolean collide(Shape mShapeA, Shape mShapeB, CollisionManifold mManifold);
}
