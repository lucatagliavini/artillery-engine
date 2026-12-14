package math.collision.broadphase;

import math.MathUtils;
import math.collision.query.OverlapUtils;
import math.shape.AABB;
import math.shape.Shape;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

public class SpatialGridBroadphase implements BroadphaseDetector {

    // --------------------------------------------------------
    // COSTANTI
    // --------------------------------------------------------

    /** Fattore moltiplicativo per la dimensione delle celle rispetto alla media delle Shape. */
    private static final double CELL_SIZE_FACTOR = 2.0;

    /** Dimensione minima della cella per evitare valori degeneri. */
    private static final double MIN_CELL_SIZE = 1.0;

    /** Soglia di variazione percentuale oltre la quale si ricalcola la cellSize (default 20%). */
    private static final double DEFAULT_RESIZE_THRESHOLD = 0.20;

    /** Numeri primi per la funzione di hashing spaziale. */
    private static final int HASH_PRIME_X = 73856093;
    private static final int HASH_PRIME_Y = 19349663;

    // --------------------------------------------------------
    // STATO INTERNO
    // --------------------------------------------------------

    /** Dimensione corrente della cella. */
    private double fCellSize;

    /** Ultima dimensione media delle Shape usata per calcolare fCellSize. */
    private double fLastAvgWidth;

    /** Soglia di variazione percentuale configurabile nel costruttore. */
    private final double fResizeThreshold;

    /** Griglia: chiave = hash della cella, valore = lista di Shape nella cella. */
    private final HashMap<Integer, List<Shape>> mGrid = new HashMap<>();

    /** Set per evitare coppie duplicate. */
    private final HashSet<CollisionPair> mPairsSet = new HashSet<>();

    // --------------------------------------------------------
    // COSTRUTTORI
    // --------------------------------------------------------

    /** Costruttore con soglia di variazione di default. */
    public SpatialGridBroadphase() {
        this(DEFAULT_RESIZE_THRESHOLD);
    }

    /** Costruttore con soglia di variazione configurabile. */
    public SpatialGridBroadphase(double fResizeThreshold) {
        this.fResizeThreshold = fResizeThreshold;
        this.fCellSize        = MIN_CELL_SIZE;
        this.fLastAvgWidth    = 0.0;
    }

    // --------------------------------------------------------
    // CALCOLO CHIAVE CELLA
    // --------------------------------------------------------

    private static int cellKey(int nCellX, int nCellY) {
        return nCellX * HASH_PRIME_X ^ nCellY * HASH_PRIME_Y;
    }

    private int cellCoordX(double x) {
        return (int) Math.floor(x / fCellSize);
    }

    private int cellCoordY(double y) {
        return (int) Math.floor(y / fCellSize);
    }

    // --------------------------------------------------------
    // UPDATE
    // --------------------------------------------------------

    @Override
    public void update(List<Shape> mShapes) {
        if (mShapes.isEmpty()) {
            mGrid.clear();
            return;
        }

        // Calcolo la dimensione media corrente delle AABB:
        double fTotalWidth = 0.0;
        for (Shape mShape : mShapes) {
            fTotalWidth += mShape.getBoundingBox().getWidth();
        }
        double fCurrentAvgWidth = fTotalWidth / mShapes.size();

        // Ricalcolo fCellSize solo se la variazione supera la soglia:
        if (needsResize(fCurrentAvgWidth)) {
            fLastAvgWidth = fCurrentAvgWidth;
            double fNewCellSize = fCurrentAvgWidth * CELL_SIZE_FACTOR;
            fCellSize = Math.max(fNewCellSize, MIN_CELL_SIZE);
        }

        // Ricostruisco la griglia con la cellSize corrente:
        mGrid.clear();
        for (Shape mShape : mShapes) {
            insertShape(mShape);
        }
    }

    /**
     * Verifica se la variazione percentuale della dimensione media
     * supera la soglia configurata.
     */
    private boolean needsResize(double fCurrentAvgWidth) {
        // Prima inizializzazione:
        if (fLastAvgWidth <= MathUtils.ZERO) {
            return true;
        }
        // Variazione percentuale rispetto all'ultima misurazione:
        double fVariation = Math.abs(fCurrentAvgWidth - fLastAvgWidth) / fLastAvgWidth;
        return fVariation > fResizeThreshold;
    }

    /**
     * Inserisce una Shape in tutte le celle che la sua AABB occupa.
     */
    private void insertShape(Shape mShape) {
        AABB mAABB = mShape.getBoundingBox();

        int nMinCellX = cellCoordX(mAABB.getMin().getX());
        int nMinCellY = cellCoordY(mAABB.getMin().getY());
        int nMaxCellX = cellCoordX(mAABB.getMax().getX());
        int nMaxCellY = cellCoordY(mAABB.getMax().getY());

        for (int cx = nMinCellX; cx <= nMaxCellX; cx++) {
            for (int cy = nMinCellY; cy <= nMaxCellY; cy++) {
                int nKey = cellKey(cx, cy);
                List<Shape> mCell = mGrid.computeIfAbsent(nKey, k -> new ArrayList<>());
                mCell.add(mShape);
            }
        }
    }

    // --------------------------------------------------------
    // COMPUTE PAIRS
    // --------------------------------------------------------

    @Override
    public void computePairs(List<Shape> mShapes, List<CollisionPair> mPairsOut) {
        mPairsOut.clear();
        mPairsSet.clear();

        for (List<Shape> mCell : mGrid.values()) {
            int nShapesInCell = mCell.size();
            if (nShapesInCell < 2) continue;

            for (int i = 0; i < nShapesInCell - 1; i++) {
                for (int j = i + 1; j < nShapesInCell; j++) {
                    Shape mShapeA = mCell.get(i);
                    Shape mShapeB = mCell.get(j);

                    if (!OverlapUtils.aabbVsAABB(
                            mShapeA.getBoundingBox(),
                            mShapeB.getBoundingBox())) {
                        continue;
                    }

                    CollisionPair mPair = new CollisionPair(mShapeA, mShapeB);
                    if (mPairsSet.add(mPair)) {
                        mPairsOut.add(mPair);
                    }
                }
            }
        }
    }

    @Override
    public String getName() {
        return "SpatialGrid";
    }
}
