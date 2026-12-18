package graphics.puppet;

import graphics.Texture;
import graphics.sprite.SpriteCutter;

/**********************************************************************************************
 * Ritaglio dei fogli dei personaggi: dal disegno su fondo magenta a pezzi trasparenti, in ARGB premoltiplicato.
 */
public final class PartSheet {

    /** Grigi piu' scuri di cosi' sono vestiti neri o contorni, non pelle da colorare (la pelle in ombra sta sopra 150). */
    private static final int MIN_SKIN_GRAY = 110;

    /** Ciano dei vestiti che prendono il colore della squadra, e quanto supera il rosso nel verde e nel blu. */
    private static final int KEY_COLOR = 0xFF19B5D6;
    private static final double KEY_CYAN = 0xB5 - 0x19;
    /** Sotto questa differenza e' un grigio o un nero appena freddo, non ciano. */
    private static final int MIN_CYAN = 10;

    /** Altezza della sfumatura con cui il contorno ricompare sotto la parte tolta (px). */
    private static final double PEEL_FADE = 50;

    /** Pezzo ritagliato e posizione del suo angolo nel foglio. */
    record Piece(Texture texture, int x, int y) {}

    private PartSheet() {
    }

    /** Pezzo della cella, premoltiplicato e ritagliato sull'ingombro; null se la cella e' vuota. */
    public static Texture cut(Texture mSheet, int nCols, int nRows, int nCol, int nRow) {
        Piece mPiece = piece(mSheet, nCols, nRows, nCol, nRow);
        return (mPiece == null) ? null : mPiece.texture();
    }

    static Piece piece(Texture mSheet, int nCols, int nRows, int nCol, int nRow) {
        int w = mSheet.getWidth() / nCols;
        int h = mSheet.getHeight() / nRows;
        SpriteCutter.Cut c = SpriteCutter.trim(mSheet, nCol * w, nRow * h, w, h);
        return (c == null) ? null : new Piece(c.texture(), c.x(), c.y());
    }

    /** Rettangolo del foglio con il magenta reso trasparente e tolto dai bordi sfumati. */
    public static Texture key(Texture mSheet, int nX, int nY, int w, int h) {
        return SpriteCutter.key(mSheet, nX, nY, w, h);
    }

    static Texture copy(Texture mSource, int nX, int nY, int w, int h, int nSide, int nBottom) {
        return SpriteCutter.copy(mSource, nX, nY, w, h, nSide, nBottom);
    }

    static Texture reduce(Texture mSource, double fScaleX, double fScaleY) {
        return SpriteCutter.scaled(mSource, fScaleX, fScaleY);
    }

    /** Colora i pixel neutri chiari (grigio del manichino = 203) con il colore dato, conservando le ombre. */
    static Texture tint(Texture mSource, int iColor) {
        Texture mOut = new Texture(mSource.getWidth(), mSource.getHeight());
        int[] mPixels = mSource.getPixels();
        for (int i = 0; i < mPixels.length; i++) {
            int p = mPixels[i];
            int a = p >>> 24;
            if (a > 0) {
                // Il confronto va fatto sul colore vero, non su quello premoltiplicato.
                int r = (p >> 16 & 255) * 255 / a;
                int g = (p >> 8 & 255) * 255 / a;
                int b = (p & 255) * 255 / a;
                boolean bNeutral = Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) < 22;
                if (bNeutral && g > MIN_SKIN_GRAY) p = a << 24 | shade(iColor, Math.min(1.1, g / 203.0), a);
            }
            mOut.setPixel(i, p);
        }
        return mOut;
    }

    /**
     * Sostituisce il ciano chiave dei vestiti col colore dato. Ogni pixel e' una quota di ciano piu' il resto: si cambia solo
     * la quota, cosi' ombre e bordi sfumati verso altri colori restano giusti (vale anche sui colori premoltiplicati).
     */
    static Texture recolor(Texture mSource, int iColor) {
        Texture mOut = new Texture(mSource.getWidth(), mSource.getHeight());
        int[] mPixels = mSource.getPixels();
        for (int i = 0; i < mPixels.length; i++) {
            int p = mPixels[i];
            int nCyan = Math.min(p >> 8 & 255, p & 255) - (p >> 16 & 255);
            mOut.setPixel(i, nCyan < MIN_CYAN ? p : swap(p, nCyan / KEY_CYAN, iColor));
        }
        return mOut;
    }

    private static int swap(int p, double fShare, int iColor) {
        int a = p >>> 24;
        int mOut = a << 24;
        for (int nShift = 0; nShift <= 16; nShift += 8) {
            double v = (p >> nShift & 255) + fShare * ((iColor >> nShift & 255) - (KEY_COLOR >> nShift & 255));
            mOut |= (int) Math.clamp(v + 0.5, 0.0, a) << nShift;
        }
        return mOut;
    }

    /** Media pesata di due colori opachi: u = 0 il primo, u = 1 il secondo. */
    static int blend(int iFirst, int iSecond, double u) {
        return over(iSecond, u, iFirst);
    }

    /** Colore schiarito o scurito e premoltiplicato, senza alpha. */
    static int shade(int iColor, double k, int nAlpha) {
        int r = (int) Math.min(255, (iColor >> 16 & 255) * k) * nAlpha / 255;
        int g = (int) Math.min(255, (iColor >> 8 & 255) * k) * nAlpha / 255;
        int b = (int) Math.min(255, (iColor & 255) * k) * nAlpha / 255;
        return r << 16 | g << 8 | b;
    }

    /** Versione in ombra, per braccio e gamba dietro al corpo. */
    static Texture darken(Texture mSource) {
        Texture mOut = new Texture(mSource.getWidth(), mSource.getHeight());
        int[] mPixels = mSource.getPixels();
        for (int i = 0; i < mPixels.length; i++) {
            int p = mPixels[i];
            mOut.setPixel(i, (p & 0xFF000000) | (int) ((p >> 16 & 255) * 0.74) << 16
                    | (int) ((p >> 8 & 255) * 0.74) << 8 | (int) ((p & 255) * 0.78));
        }
        return mOut;
    }

    /** Ellisse piena di un colore opaco, con bordo sfumato (4x4 campioni per pixel), sopra o sotto il disegno. */
    static void ellipse(Texture mTarget, double fX, double fY, double fWidth, double fHeight, int iColor, boolean bUnder) {
        double cx = fX + fWidth / 2, cy = fY + fHeight / 2;
        for (int y = Math.max(0, (int) fY); y < Math.min(mTarget.getHeight(), fY + fHeight + 1); y++) {
            for (int x = Math.max(0, (int) fX); x < Math.min(mTarget.getWidth(), fX + fWidth + 1); x++) {
                int n = 0;
                for (int i = 0; i < 16; i++) {
                    double dx = (x + (i % 4 + 0.5) / 4 - cx) / (fWidth / 2);
                    double dy = (y + (i / 4 + 0.5) / 4 - cy) / (fHeight / 2);
                    if (dx * dx + dy * dy <= 1) n++;
                }
                if (n == 0) continue;
                int p = mTarget.getPixel(x, y);
                mTarget.setPixel(x, y, bUnder ? under(p, iColor, n / 16.0) : over(0xFF000000 | iColor, n / 16.0, p));
            }
        }
    }

    private static int over(int iTop, double a, int iBottom) {
        int mOut = 0;
        for (int nShift = 0; nShift <= 24; nShift += 8) {
            mOut |= (int) ((iTop >>> nShift & 255) * a + (iBottom >>> nShift & 255) * (1 - a)) << nShift;
        }
        return mOut;
    }

    /** Pixel premoltiplicato con sotto un colore opaco al (a * 100)%. */
    private static int under(int iTop, int iColor, double a) {
        double f = a * (1 - (iTop >>> 24) / 255.0);
        int mOut = 0;
        for (int nShift = 0; nShift <= 24; nShift += 8) {
            mOut |= (int) Math.min(255, (iTop >>> nShift & 255) + ((0xFF000000 | iColor) >>> nShift & 255) * f) << nShift;
        }
        return mOut;
    }

    /**
     * Toglie una fascia larga fWidth lungo il bordo del pezzo (il contorno disegnato), solo sopra la riga fBottom; negli
     * ultimi PEEL_FADE pixel il contorno ricompare sfumando.
     */
    static Texture peel(Texture mSource, double fWidth, double fBottom) {
        int w = mSource.getWidth(), h = mSource.getHeight();
        double[] fDistance = edgeDistance(mSource);
        Texture mOut = new Texture(w, h);
        for (int i = 0; i < w * h; i++) {
            double fPeel = Math.clamp((fBottom - i / w) / PEEL_FADE, 0.0, 1.0);
            double fKeep = 1 - fPeel * (1 - Math.clamp(fDistance[i] - fWidth, 0.0, 1.0));
            mOut.setPixel(i, over(mSource.getPixels()[i], fKeep, 0));
        }
        return mOut;
    }

    /** Distanza di ogni pixel dal trasparente piu' vicino (fuori dalla texture compreso), in due passate. */
    private static double[] edgeDistance(Texture t) {
        int w = t.getWidth(), h = t.getHeight(), n = w + 2;
        double[] d = new double[n * (h + 2)];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = (y + 1) * n + x + 1;
                if (t.getPixel(x, y) >>> 24 < 128) continue;
                d[i] = Math.min(Math.min(d[i - 1], d[i - n]) + 1, Math.min(d[i - n - 1], d[i - n + 1]) + Math.sqrt(2));
            }
        }
        double[] mOut = new double[w * h];
        for (int y = h - 1; y >= 0; y--) {
            for (int x = w - 1; x >= 0; x--) {
                int i = (y + 1) * n + x + 1;
                d[i] = Math.min(d[i], Math.min(Math.min(d[i + 1], d[i + n]) + 1, Math.min(d[i + n - 1], d[i + n + 1]) + Math.sqrt(2)));
                mOut[y * w + x] = d[i];
            }
        }
        return mOut;
    }
}
