package graphics;

import java.util.Arrays;

public class Texture {

    // Enum per il wrapping mode:
    public enum WrapMode {
        REPEAT,     // Ripete la texture (tiling)
        CLAMP,      // Clamp ai bordi
        MIRROR      // Specchia la texture
    }

    // Enum per il filtering mode:
    public enum FilterMode {
        NEAREST,    // Nearest neighbor (pixelato)
        BILINEAR    // Bilinear interpolation (smooth)
    }

    // Valore di default:
    protected static final int DEFAULT_PIXEL = 0x00000000;

    // Inizializzazione WIDTH e HEIGHT:
    protected int mWidth;
    protected int mHeight;
    protected final int[] mPixels;

    // Modalità di wrapping e filtering (default):
    protected WrapMode mWrapMode;
    protected FilterMode mFilterMode;

    /** Inizializziamo la texture per poter disegnare. */
    public Texture(int mWidth, int mHeight) {
        this.mWidth = mWidth;
        this.mHeight = mHeight;
        this.mPixels = new int[mWidth * mHeight];
        this.mWrapMode = WrapMode.REPEAT;
        this.mFilterMode = FilterMode.NEAREST;
    }

    /** Restituisco larghezza. */
    public int getWidth() {
        return this.mWidth;
    }

    /** Restituisco altezza. */
    public int getHeight() {
        return this.mHeight;
    }

    /** Metodo per clear ottimizzato. */
    public void clear() {
        this.clear(0xff000000);
    }

    /** Metodo per clear pixel con un colore. */
    public void clear(int color) {
        Arrays.fill(this.mPixels, color);
    }

    /** Metodo convertire x, y in index: */
    public int toIndex(int x, int y) {
        if (x < 0 || x >= this.mWidth ||
            y < 0 || y >= this.mHeight) return -1;
        // Altrimenti converto:
        return (this.mWidth * y) + x;
    }

    /** Preleviamo il pixel. */
    public int getPixel(int x, int y) {
        int index = this.toIndex(x, y);
        if( index < 0 ) return DEFAULT_PIXEL;
        return this.mPixels[index];
    }

    /** Metodo ottimizzato per renderizzare su pixel. */
    public void setPixel(int index, int value) {
        if (index < 0 || index >= this.mPixels.length) return;
        this.mPixels[index] = value;
    }

    /** Settiamo il pixel. */
    public void setPixel(int x, int y, int value) {
        int index = this.toIndex(x, y);
        if( index < 0 ) return;
        this.mPixels[index] = value;
    }

    /** Prelevo tutti i pixel. */
    public int[] getPixels() {
        return this.mPixels;
    }

    /** Setter per wrap mode. */
    public void setWrapMode(WrapMode mode) {
        this.mWrapMode = mode;
    }

    /** Setter per filter mode. */
    public void setFilterMode(FilterMode mode) {
        this.mFilterMode = mode;
    }

    /** Getter per wrap mode. */
    public WrapMode getWrapMode() {
        return this.mWrapMode;
    }

    /** Getter per filter mode. */
    public FilterMode getFilterMode() {
        return this.mFilterMode;
    }

    /** Sample texture con coordinate UV normalizzate (0.0 - 1.0).
     * Applica wrapping e filtering secondo i mode impostati.
     */
    public int sampleUV(double u, double v) {
        // Applica wrapping:
        u = this.applyWrap(u);
        v = this.applyWrap(v);

        // Converti da UV a coordinate pixel:
        double x = u * (this.mWidth - 1);
        double y = v * (this.mHeight - 1);

        // Applica filtering:
        if (this.mFilterMode == FilterMode.NEAREST) {
            return this.sampleNearest(x, y);
        } else {
            return this.sampleBilinear(x, y);
        }
    }

    /** Applica il wrapping mode a una coordinata normalizzata. */
    private double applyWrap(double coord) {
        switch (this.mWrapMode) {
            case REPEAT:
                // Wrapping con modulo (tiling):
                coord = coord - Math.floor(coord);
                break;
            case CLAMP:
                // Clamp tra 0.0 e 1.0:
                if (coord < 0.0) coord = 0.0;
                if (coord > 1.0) coord = 1.0;
                break;
            case MIRROR:
                // Mirror wrapping:
                coord = coord - Math.floor(coord);
                int tile = (int) Math.floor(coord);
                if (tile % 2 == 1) {
                    coord = 1.0 - coord;
                }
                break;
        }
        return coord;
    }

    /** Sampling nearest neighbor (pixelato, veloce). */
    private int sampleNearest(double x, double y) {
        int px = (int) Math.round(x);
        int py = (int) Math.round(y);

        // Clamp per sicurezza:
        if (px < 0) px = 0;
        if (px >= this.mWidth) px = this.mWidth - 1;
        if (py < 0) py = 0;
        if (py >= this.mHeight) py = this.mHeight - 1;

        return this.getPixel(px, py);
    }

    /** Sampling bilinear (smooth, più lento).
     * Interpola tra i 4 pixel vicini.
     */
    private int sampleBilinear(double x, double y) {
        // Trova i 4 pixel vicini:
        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        int x1 = x0 + 1;
        int y1 = y0 + 1;

        // Clamp:
        if (x0 < 0) x0 = 0;
        if (x0 >= this.mWidth) x0 = this.mWidth - 1;
        if (x1 < 0) x1 = 0;
        if (x1 >= this.mWidth) x1 = this.mWidth - 1;
        if (y0 < 0) y0 = 0;
        if (y0 >= this.mHeight) y0 = this.mHeight - 1;
        if (y1 < 0) y1 = 0;
        if (y1 >= this.mHeight) y1 = this.mHeight - 1;

        // Preleva i 4 pixel:
        int c00 = this.getPixel(x0, y0);
        int c10 = this.getPixel(x1, y0);
        int c01 = this.getPixel(x0, y1);
        int c11 = this.getPixel(x1, y1);

        // Pesi per interpolazione:
        double fx = x - x0;
        double fy = y - y0;

        // Interpola per ogni componente colore (ARGB):
        int a = this.interpolateComponent(c00, c10, c01, c11, fx, fy, 24);
        int r = this.interpolateComponent(c00, c10, c01, c11, fx, fy, 16);
        int g = this.interpolateComponent(c00, c10, c01, c11, fx, fy, 8);
        int b = this.interpolateComponent(c00, c10, c01, c11, fx, fy, 0);

        // Ricomponi il colore:
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /** Interpola una singola componente colore tra 4 pixel. */
    private int interpolateComponent(int c00, int c10, int c01, int c11, 
                                     double fx, double fy, int shift) {
        // Estrae la componente:
        int v00 = (c00 >> shift) & 0xFF;
        int v10 = (c10 >> shift) & 0xFF;
        int v01 = (c01 >> shift) & 0xFF;
        int v11 = (c11 >> shift) & 0xFF;

        // Interpolazione bilineare:
        double v0 = v00 * (1.0 - fx) + v10 * fx;
        double v1 = v01 * (1.0 - fx) + v11 * fx;
        double v = v0 * (1.0 - fy) + v1 * fy;

        // Clamp e ritorna:
        int result = (int) v;
        if (result < 0) result = 0;
        if (result > 255) result = 255;
        return result;
    }
}
