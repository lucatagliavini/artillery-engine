package math.shape;

public enum ShapeType {
    /** Inseriamo gli indici per le shape,
    in modo che possiamo usarli come index. */
    CIRCLE(0),
    AABB(1),
    POLYGON(2);

    private final int nIndex;

    /** Fornisco al costruttre l'index. */
    ShapeType(int nIndex) {
        this.nIndex = nIndex;
    }

    /** Restituisco l'index della shape. */
    public int getIndex() {
        return nIndex;
    }
}
