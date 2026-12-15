package terrain;

/**********************************************************************************************
 * Maschera del terreno: una cella per pixel di mondo (EMPTY, DIRT distruttibile, BEDROCK
 * indistruttibile). Fuori mappa: sinistra, destra e alto sono BEDROCK (bordi chiusi),
 * sotto e' EMPTY (si cade in acqua).
 * Le modifiche accumulano una regione "sporca" che il renderer consuma per aggiornare
 * solo i pixel cambiati.
 */
public final class TerrainMask {

    public static final byte EMPTY = 0;
    public static final byte DIRT = 1;
    public static final byte BEDROCK = 2;

    private final int nWidth;
    private final int nHeight;
    private final byte[] mCells;
    private IntRect mDirty = null;
    private int nSolid = 0;


    public TerrainMask(int nWidth, int nHeight) {
        if (nWidth <= 0 || nHeight <= 0) {
            throw new IllegalArgumentException("Dimensioni della maschera non valide: " + nWidth + "x" + nHeight);
        }
        this.nWidth = nWidth;
        this.nHeight = nHeight;
        this.mCells = new byte[nWidth * nHeight];
    }

    public int width() {
        return this.nWidth;
    }

    public int height() {
        return this.nHeight;
    }

    /** Tipo di cella; fuori mappa BEDROCK (sinistra, destra, alto) o EMPTY (sotto). */
    public byte get(int x, int y) {
        if (x < 0 || x >= this.nWidth || y < 0) return BEDROCK;
        if (y >= this.nHeight) return EMPTY;
        return this.mCells[y * this.nWidth + x];
    }

    /** Imposta una cella (fuori mappa ignorato) e la marca sporca. */
    public void set(int x, int y, byte nType) {
        if (x < 0 || x >= this.nWidth || y < 0 || y >= this.nHeight) return;
        int i = y * this.nWidth + x;
        if (this.mCells[i] == nType) return;
        if (this.mCells[i] == EMPTY) this.nSolid++;
        if (nType == EMPTY) this.nSolid--;
        this.mCells[i] = nType;
        this.markDirty(new IntRect(x, y, 1, 1));
    }

    public boolean isSolid(int x, int y) {
        return this.get(x, y) != EMPTY;
    }

    /**
     * Svuota le celle DIRT il cui centro dista al massimo r da (cx, cy). BEDROCK resta.
     * @return numero di celle rimosse (0 per input non validi)
     */
    public int carveCircle(double fCx, double fCy, double fR) {
        if (!Double.isFinite(fCx) || !Double.isFinite(fCy) || !Double.isFinite(fR) || fR <= 0) return 0;
        IntRect mBox = new IntRect(
                (int) Math.floor(fCx - fR), (int) Math.floor(fCy - fR),
                (int) Math.ceil(fCx + fR) - (int) Math.floor(fCx - fR) + 1,
                (int) Math.ceil(fCy + fR) - (int) Math.floor(fCy - fR) + 1).clip(this.nWidth, this.nHeight);
        if (mBox == null) return 0;
        double fR2 = fR * fR;
        int nRemoved = 0;
        for (int y = mBox.y(); y < mBox.y() + mBox.h(); y++) {
            double fDy = y + 0.5 - fCy;
            int nRow = y * this.nWidth;
            for (int x = mBox.x(); x < mBox.x() + mBox.w(); x++) {
                double fDx = x + 0.5 - fCx;
                if (fDx * fDx + fDy * fDy <= fR2 && this.mCells[nRow + x] == DIRT) {
                    this.mCells[nRow + x] = EMPTY;
                    nRemoved++;
                }
            }
        }
        this.nSolid -= nRemoved;
        this.markDirty(mBox);
        return nRemoved;
    }

    /** Regione modificata dall'ultima chiamata (null se nessuna); poi la azzera. */
    public IntRect consumeDirtyRect() {
        IntRect mResult = this.mDirty;
        this.mDirty = null;
        return mResult;
    }

    /** Segna una regione da ridisegnare (limitata alla mappa). */
    public void markDirty(IntRect mRect) {
        IntRect mInside = mRect.clip(this.nWidth, this.nHeight);
        if (mInside != null) this.mDirty = mInside.union(this.mDirty);
    }

    public void markAllDirty() {
        this.mDirty = new IntRect(0, 0, this.nWidth, this.nHeight);
    }

    /** Hash FNV-1a a 64 bit di dimensioni e celle (per verificare il determinismo). */
    public long hash() {
        long nHash = 0xcbf29ce484222325L;
        nHash = fnv(nHash, this.nWidth);
        nHash = fnv(nHash, this.nHeight);
        for (byte nCell : this.mCells) {
            nHash ^= nCell & 0xFF;
            nHash *= 0x100000001b3L;
        }
        return nHash;
    }

    /** Celle non vuote (contatore aggiornato a ogni modifica). */
    public int solidCount() {
        return this.nSolid;
    }

    // ---------------------------------------------------------------

    private static long fnv(long nHash, int nValue) {
        for (int i = 0; i < 4; i++) {
            nHash ^= (nValue >>> (i * 8)) & 0xFF;
            nHash *= 0x100000001b3L;
        }
        return nHash;
    }
}
