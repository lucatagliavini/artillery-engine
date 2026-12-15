package effects;

import core.log.Log;
import core.log.LogCategory;
import graphics.Texture;
import resources.TextureLoader;

import java.util.Arrays;

/**********************************************************************************************
 * Sprite delle particelle in ARGB premoltiplicato, da disegnare sempre in SRC_OVER (design 5.14):
 * alpha pieno = corpo opaco, alpha 0 con colore = luce additiva, valori intermedi = transizione.
 * I fogli sono griglie 3x3 di varianti su nero puro: la luminosita' diventa alpha e sceglie il colore
 * nella scala dell'immagine (Art), quindi le tinte si cambiano qui senza rifare i fogli.
 */
public final class ParticleSprites {

    /** Immagini disponibili. Il foglio da' solo la forma: il colore va da iLow (parti scure) a iHigh (parti chiare). */
    public enum Art {
        SMOKE("smoke.png", 0x3A3735, 0x827B74, 1.0),
        HAZE("smoke_haze.png", 0x3A3634, 0x6A625C, 0.9),
        WISP("smoke_wisp.png", 0x6A645F, 0xA8A098, 1.0),
        /** Colore del terreno, scelto al caricamento. */
        DUST("smoke.png", 0, 0, 1.0),
        FIREBALL("fire.png", 0xFFA000, 0xFFDC38, 0.6),
        FLAME("flame.png", 0xFF6A00, 0xFFD850, 0.5),
        SPARK(null, 0, 0xFFB040, 0.0),
        FLASH(null, 0, 0xFFE0A0, 0.0);

        /** null = sfumatura radiale generata dal codice. */
        private final String mSheet;
        private final int iLow, iHigh;
        /** 1 = corpo opaco, 0 = luce additiva. */
        private final double fOpacity;

        Art(String mSheet, int iLow, int iHigh, double fOpacity) {
            this.mSheet = mSheet;
            this.iLow = iLow;
            this.iHigh = iHigh;
            this.fOpacity = fOpacity;
        }
    }

    /** Lato di uno sprite (px). */
    public static final int SIZE = 128;
    /** Quota della base nelle forme dritte (fiammelle, fili di fumo), dall'alto: frazione del lato. */
    public static final double BASE = 0.88;
    /** Varianti per lato del foglio. */
    public static final int GRID = 3;
    private static final int MIN_SHEET = 48;
    /** Sotto questa luminosita' il pixel e' sfondo. */
    private static final double MIN_LUMINANCE = 4.0;


    private ParticleSprites() {
    }

    /** Sprite di un'immagine, uno per variante. */
    public static Texture[] load(Art a, int iDustColor) {
        if (a.mSheet == null) {
            Texture[] mSprites = new Texture[GRID * GRID];
            Arrays.fill(mSprites, radial(a.iHigh, a.fOpacity));
            return mSprites;
        }
        boolean bDust = a == Art.DUST;
        Texture[] mSprites = fromSheet(TextureLoader.loadTexture("particles/" + a.mSheet),
                bDust ? iDustColor : a.iLow, bDust ? iDustColor : a.iHigh, a.fOpacity);
        if (a == Art.FLAME || a == Art.WISP) {
            for (int i = 0; i < mSprites.length; i++) mSprites[i] = alignBase(mSprites[i]);
        }
        return mSprites;
    }

    /**
     * Ritaglia le varianti dal foglio.
     * @param iLow colore RGB delle parti scure
     * @param iHigh colore RGB delle parti chiare
     * @param fOpacity 1 = opaco, 0 = luce additiva
     * @return sempre GRID x GRID sprite; sfumature radiali se il foglio non e' utilizzabile
     */
    public static Texture[] fromSheet(Texture mSheet, int iLow, int iHigh, double fOpacity) {
        Texture[] mSprites = new Texture[GRID * GRID];
        if (mSheet == null || mSheet.getWidth() < MIN_SHEET || mSheet.getHeight() < MIN_SHEET) {
            Log.error(LogCategory.RENDER, "Foglio delle particelle assente o troppo piccolo: uso sfumature generate");
            Arrays.fill(mSprites, radial(iHigh, fOpacity));
            return mSprites;
        }
        int nCellW = mSheet.getWidth() / GRID, nCellH = mSheet.getHeight() / GRID;
        for (int k = 0; k < mSprites.length; k++) {
            mSprites[k] = cell(mSheet, k % GRID * nCellW, k / GRID * nCellH, nCellW, nCellH, iLow, iHigh, fOpacity);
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
    private static Texture cell(Texture mSheet, int nX, int nY, int nW, int nH, int iLow, int iHigh, double fOpacity) {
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
                // Luminosita' percepita: il rosso conta poco, il giallo molto.
                double m = (0.30 * r + 0.59 * g + 0.11 * b) / n;
                if (m < MIN_LUMINANCE) {
                    t.setPixel(x, y, 0);
                } else {
                    double w = m / 255.0;
                    t.setPixel(x, y, pack(m * fOpacity, w * mix(red(iLow), red(iHigh), w),
                            w * mix(green(iLow), green(iHigh), w), w * mix(blue(iLow), blue(iHigh), w)));
                }
            }
        }
        return t;
    }

    /** Sposta la forma in verticale finche' la sua base (ultima riga con almeno 1/4 dell'alpha massimo) arriva a BASE. */
    private static Texture alignBase(Texture t) {
        int nPeak = 0, nBase = 0;
        for (int c : t.getPixels()) nPeak = Math.max(nPeak, c >>> 24);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) if ((t.getPixel(x, y) >>> 24) * 4 >= nPeak) nBase = y + 1;
        }
        int nShift = (int) Math.round(BASE * SIZE) - nBase;
        Texture mOut = new Texture(SIZE, SIZE);
        for (int y = 0; y < SIZE; y++) {
            int v = y - nShift;
            for (int x = 0; x < SIZE; x++) mOut.setPixel(x, y, v < 0 || v >= SIZE ? 0 : t.getPixel(x, v));
        }
        return mOut;
    }

    private static double mix(double a, double b, double w) {
        return a + (b - a) * w;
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
