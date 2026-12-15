package effects;

import graphics.Texture;

import java.util.Arrays;
import java.util.function.DoubleUnaryOperator;

/**********************************************************************************************
 * Buio e luci dello schermo in una texture a bassa risoluzione, da ricalcolare a ogni frame e
 * stendere una volta in SRC_OVER sulla scena (design sez. 5.14): alpha = buio, colore = tinta calda della luce.
 * Ogni luce riduce il buio residuo: sovrapponendosi non superano mai la luce piena.
 * Coordinate e raggi sono in pixel virtuali dello schermo.
 */
public final class LightMap {

    private static final int MAX_WIDTH = 320;
    private static final int MAX_HEIGHT = 180;
    /** Colore aggiunto dalla luce piena nel buio totale. */
    private static final int TINT = 0x503010;

    private final int nWidth;
    private final int nHeight;
    /** Texel per pixel virtuale. */
    private final double fScale;
    private final float fDarkness;
    private final Texture mTexture;
    /** Buio residuo per texel: 1 = nessuna luce, 0 = luce piena. */
    private final float[] mDark;


    /** @param fAmbient luce ambiente: 1 = giorno pieno, 0 = buio totale */
    public LightMap(int nVirtualW, int nVirtualH, double fAmbient) {
        this.fScale = Math.min(1.0, Math.min((double) MAX_WIDTH / nVirtualW, (double) MAX_HEIGHT / nVirtualH));
        // Il margine evita un texel in piu' per gli errori di arrotondamento.
        this.nWidth = (int) Math.ceil(nVirtualW * this.fScale - 1e-6);
        this.nHeight = (int) Math.ceil(nVirtualH * this.fScale - 1e-6);
        this.fDarkness = (float) (1.0 - fAmbient);
        this.mTexture = new Texture(this.nWidth, this.nHeight);
        this.mDark = new float[this.nWidth * this.nHeight];
        this.clear();
    }

    /** Toglie tutte le luci. */
    public void clear() {
        Arrays.fill(this.mDark, 1.0f);
    }

    /** Luce circolare, piena al centro e nulla al raggio. I valori non validi sono ignorati. */
    public void addLight(double fX, double fY, double fRadius, double fIntensity) {
        if (!Double.isFinite(fX) || !Double.isFinite(fY) || !Double.isFinite(fRadius) || !Double.isFinite(fIntensity)
                || fRadius <= 0 || fIntensity <= 0) return;
        double cx = fX * this.fScale, cy = fY * this.fScale, r = fRadius * this.fScale;
        int x0 = (int) Math.max(0, Math.floor(cx - r)), x1 = (int) Math.min(this.nWidth - 1, Math.floor(cx + r));
        int y0 = (int) Math.max(0, Math.floor(cy - r)), y1 = (int) Math.min(this.nHeight - 1, Math.floor(cy + r));
        double fInvR2 = 1.0 / (r * r);
        for (int y = y0; y <= y1; y++) {
            double dy = y + 0.5 - cy;
            for (int x = x0; x <= x1; x++) {
                double dx = x + 0.5 - cx, z = 1.0 - (dx * dx + dy * dy) * fInvR2;
                if (z > 0) this.lighten(y * this.nWidth + x, z * z * fIntensity);
            }
        }
    }

    /**
     * Luce di un liquido: piena sotto la superficie, sfumata nei fReach pixel sopra.
     * @param fSurfaceY y della superficie per ogni x dello schermo
     */
    public void addGlowBelow(DoubleUnaryOperator fSurfaceY, double fReach) {
        if (!Double.isFinite(fReach) || fReach <= 0) return;
        double r = fReach * this.fScale;
        for (int x = 0; x < this.nWidth; x++) {
            double fTop = fSurfaceY.applyAsDouble((x + 0.5) / this.fScale) * this.fScale;
            if (!Double.isFinite(fTop)) continue;
            for (int y = (int) Math.max(0, Math.floor(fTop - r)); y < this.nHeight; y++) {
                double z = Math.min(1.0, 1.0 - (fTop - (y + 0.5)) / r);
                if (z > 0) this.lighten(y * this.nWidth + x, z * z);
            }
        }
    }

    private void lighten(int i, double fLight) {
        this.mDark[i] *= (float) (1.0 - Math.min(1.0, fLight));
    }

    /** Scrive buio e luci nella texture (ARGB premoltiplicato). */
    public void bake() {
        int[] mPixels = this.mTexture.getPixels();
        float fR = (TINT >> 16 & 0xFF) * this.fDarkness, fG = (TINT >> 8 & 0xFF) * this.fDarkness, fB = (TINT & 0xFF) * this.fDarkness;
        float fA = 255.0f * this.fDarkness;
        for (int i = 0; i < mPixels.length; i++) {
            float d = this.mDark[i], fLit = 1.0f - d;
            mPixels[i] = (int) (fA * d + 0.5f) << 24 | (int) (fR * fLit + 0.5f) << 16
                    | (int) (fG * fLit + 0.5f) << 8 | (int) (fB * fLit + 0.5f);
        }
    }

    public Texture texture() {
        return this.mTexture;
    }

    /** Larghezza in pixel virtuali a cui stendere la texture (puo' superare di poco lo schermo). */
    public double drawWidth() {
        return this.nWidth / this.fScale;
    }

    /** Altezza in pixel virtuali a cui stendere la texture. */
    public double drawHeight() {
        return this.nHeight / this.fScale;
    }
}
