package math.collision.narrowphase;

import math.collision.manifold.CollisionManifold;
import math.shape.*;

public class NarrowphaseDispatcher {

    // --------------------------------------------------------
    // DISPATCH TABLE 3x3: CIRCLE=0, AABB=1, POLYGON=2
    // --------------------------------------------------------
    private static final NarrowphaseHandler[][] DISPATCH_TABLE =
            new NarrowphaseHandler[3][3];

    static {
        // Circle vs Circle:
        DISPATCH_TABLE[0][0] = (a, b, m) ->
                CircleVsCircle.collide((Circle) a, (Circle) b, m);

        // Circle vs AABB:
        DISPATCH_TABLE[0][1] = (a, b, m) ->
                CircleVsAABB.collide((Circle) a, (AABB) b, m);

        // AABB vs Circle:
        DISPATCH_TABLE[1][0] = (a, b, m) ->
                CircleVsAABB.collide((Circle) b, (AABB) a, m);

        // AABB vs AABB:
        DISPATCH_TABLE[1][1] = (a, b, m) ->
                AABBvsAABB.collide((AABB) a, (AABB) b, m);

        // Circle vs Polygon:
        DISPATCH_TABLE[0][2] = (a, b, m) ->
                CircleVsPolygon.collide((Circle) a, (Polygon) b, m);

        // Polygon vs Circle:
        DISPATCH_TABLE[2][0] = (a, b, m) ->
                CircleVsPolygon.collide((Circle) b, (Polygon) a, m);

        // AABB vs Polygon:
        DISPATCH_TABLE[1][2] = (a, b, m) ->
                AABBVsPolygon.collide((AABB) a, (Polygon) b, m);

        // Polygon vs AABB:
        DISPATCH_TABLE[2][1] = (a, b, m) ->
                AABBVsPolygon.collide((AABB) b, (Polygon) a, m);

        // Polygon vs Polygon:
        DISPATCH_TABLE[2][2] = (a, b, m) ->
                PolygonVsPolygon.collide((Polygon) a, (Polygon) b, m);
    }

    // --------------------------------------------------------
    // DISPATCH
    // --------------------------------------------------------

    /**
     * Esegue il test di collisione corretto in base ai tipi delle Shape.
     * Lookup O(1) sulla dispatch table.
     *
     * @return true se le Shape si sovrappongono, false altrimenti.
     */
    public boolean dispatch(Shape mShapeA, Shape mShapeB,
                            CollisionManifold mManifold) {
        int nIndexA = mShapeA.getType().getIndex();
        int nIndexB = mShapeB.getType().getIndex();
        NarrowphaseHandler mHandler = DISPATCH_TABLE[nIndexA][nIndexB];
        if (mHandler == null) return false;
        return mHandler.collide(mShapeA, mShapeB, mManifold);
    }

    /**
     * Registra un handler personalizzato per una coppia di tipi.
     * Utile per estendere il sistema con nuove Shape senza modificare
     * il codice esistente — principio Open/Closed.
     *
     * @param typeA  tipo della prima Shape
     * @param typeB  tipo della seconda Shape
     * @param handler handler da registrare
     */
    public void registerHandler(ShapeType typeA, ShapeType typeB,
                                NarrowphaseHandler handler) {
        DISPATCH_TABLE[typeA.getIndex()][typeB.getIndex()] = handler;
    }

    /**
     * Verifica se esiste un handler per la coppia di tipi specificata.
     */
    public boolean hasHandler(ShapeType typeA, ShapeType typeB) {
        return DISPATCH_TABLE[typeA.getIndex()][typeB.getIndex()] != null;
    }
}
