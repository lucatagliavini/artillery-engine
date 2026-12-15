package effects;

import core.log.Log;
import core.log.LogCategory;
import graphics.Texture;

import java.util.Arrays;

/**********************************************************************************************
 * Sprite delle particelle in ARGB premoltiplicato, da disegnare sempre in SRC_OVER (design 5.14):
 * alpha pieno = corpo opaco, alpha 0 con colore = luce additiva, valori intermedi = transizione.
 * I fogli sono griglie 3x3 di varianti su nero puro: la luminosita' diventa alpha.
 */
public final class ParticleSprites {

    /** Lato di uno sprite (px). */
    public static final int SIZE = 128;
    /** Varianti per lato del foglio. */
    public static final int GRID = 3;
    private static final int MIN_SHEET = 48;
    /** Sotto questa luminosita' il pixel e' sfondo. */
    private static final double MIN_LUMINANCE = 4.0;


    private ParticleSprites() {
    }

    /**
     * Ritaglia le varianti dal foglio.
     * @param mTint colore RGB uniforme, null = colori dell'immagine
     * @param fOpacity 1 = opaco, 0 = luce additiva
     * @return sempre GRID x GRID sprite; sfumature radiali se il foglio non e' utilizzabile
     */
    public static Texture[] fromSheet(Texture mSheet, Integer mTint, double fOpacity) {
        Texture[] mSprites = new Texture[GRID * GRID];
        if (mSheet == null || mSheet.getWidth() < MIN_SHEET || mSheet.getHeight() < MIN_SHEET) {
            Log.error(LogCategory.RENDER, "Foglio delle particelle assente o troppo piccolo: uso sfumature generate");
            Arrays.fill(mSprites, radial(mTint == null ? 0xFFFFFFFF : mTint, fOpacity));
            return mSprites;
        }
        int nCellW = mSheet.getWidth() / GRID, nCellH = mSheet.getHeight() / GRID;
        for (int k = 0; k < mSprites.length; k++) {
            mSprites[k] = cell(mSheet, k % GRID * nCellW, k / GRID * nCellH, nCellW, nCellH, mTint, fOpacity);
        }
        return mSprites;
    }

    /** Sfumatura circolare del colore dato (il suo alpha e' ignorato), nulla al bordo. */
    public static Texture radial(int argb, double fOpacity) {
        Texture t = new Texture(SIZE, SIZE);
        double fHalf = SIZE / 2.0;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                double d = Math.min(1.0, Math.hypot(x + 0.5 - fHalf, y + 0.5 - fHalf) / fHalf);
                double w = (1.0 - d) * (1.0 - d) * (1.0 + 2.0 * d);
                t.setPixel(x, y, pack(255 * w * fOpacity, red(argb) * w, green(argb) * w, blue(argb) * w));
            }
        }
        return t;
    }

    /** Una cella ridotta (o ingrandita) a SIZE: ogni pixel e' la media dell'area corrispondente. */
    private static Texture cell(Texture mSheet, int nX, int nY, int nW, int nH, Integer mTint, double fOpacity) {
        Texture t = new Texture(SIZE, SIZE);
        for (int y = 0; y < SIZE; y++) {
            int v0 = nY + y * nH / SIZE, v1 = Math.max(v0 + 1, nY + (y + 1) * nH / SIZE);
            for (int x = 0; x < SIZE; x++) {
                int u0 = nX + x * nW / SIZE, u1 = Math.max(u0 + 1, nX + (x + 1) * nW / SIZE);
                double r = 0, g = 0, b = 0;
                for (int v = v0; v < v1; v++) {
                    for (int u = u0; u < u1; u++) {
                        int c = mSheet.getPixel(u, v);
                        r += red(c);
                        g += green(c);
                        b += blue(c);
                    }
                }
                int n = (u1 - u0) * (v1 - v0);
                double m = Math.max(r, Math.max(g, b)) / n;
                if (m < MIN_LUMINANCE) {
                    t.setPixel(x, y, 0);
                } else if (mTint == null) {
                    t.setPixel(x, y, pack(m * fOpacity, r / n, g / n, b / n));
                } else {
                    double w = m / 255.0;
                    t.setPixel(x, y, pack(m * fOpacity, red(mTint) * w, green(mTint) * w, blue(mTint) * w));
                }
            }
        }
        return t;
    }

    private static int pack(double a, double r, double g, double b) {
        return (int) Math.round(a) << 24 | (int) Math.round(r) << 16 | (int) Math.round(g) << 8 | (int) Math.round(b);
    }

    private static int red(int c) {
        return (c >> 16) & 0xFF;
    }

    private static int green(int c) {
        return (c >> 8) & 0xFF;
    }

    private static int blue(int c) {
        return c & 0xFF;
    }
}
