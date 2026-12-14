package terrain;

/** Rettangolo intero (pixel/celle): origine in alto a sinistra, larghezza e altezza. */
public record IntRect(int x, int y, int w, int h) {

    /** Rettangolo minimo che contiene entrambi. */
    public IntRect union(IntRect mOther) {
        if (mOther == null) return this;
        int nX0 = Math.min(this.x, mOther.x), nY0 = Math.min(this.y, mOther.y);
        int nX1 = Math.max(this.x + this.w, mOther.x + mOther.w);
        int nY1 = Math.max(this.y + this.h, mOther.y + mOther.h);
        return new IntRect(nX0, nY0, nX1 - nX0, nY1 - nY0);
    }

    /** Intersezione con [0,width) x [0,height); null se vuota. */
    public IntRect clip(int nWidth, int nHeight) {
        int nX0 = Math.max(0, this.x), nY0 = Math.max(0, this.y);
        int nX1 = Math.min(nWidth, this.x + this.w), nY1 = Math.min(nHeight, this.y + this.h);
        if (nX1 <= nX0 || nY1 <= nY0) return null;
        return new IntRect(nX0, nY0, nX1 - nX0, nY1 - nY0);
    }
}
