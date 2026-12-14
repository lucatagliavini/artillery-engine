package math.collision.broadphase;

import math.shape.Shape;

import java.util.List;

public interface BroadphaseDetector {

    /**
     * Calcola le coppie di Shape candidate alla collisione.
     * Le coppie restituite hanno AABB sovrapposte ma potrebbero
     * non collidere realmente — il narrowphase fa la verifica finale.
     *
     * @param mShapes lista di tutte le Shape nel mondo
     * @param mPairsOut lista pre-allocata dove scrivere le coppie trovate
     */
    void computePairs(List<Shape> mShapes, List<CollisionPair> mPairsOut);

    /**
     * Aggiorna le strutture dati interne dopo che le Shape
     * si sono mosse. Chiamato una volta per frame prima di computePairs().
     *
     * @param mShapes lista di tutte le Shape nel mondo
     */
    void update(List<Shape> mShapes);

    /**
     * Restituisce il nome dell'algoritmo, utile per il benchmark.
     */
    String getName();
}