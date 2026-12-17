package graphics.puppet;

import graphics.Texture;

/**********************************************************************************************
 * Ritaglio dei fogli dei personaggi: dal disegno su fondo magenta a pezzi trasparenti, in ARGB premoltiplicato.
 */
public final class PartSheet {

    /** Differenza min(r,b)-g del magenta: sotto KEY_START e' disegno, da KEY_START + KEY_RANGE in su e' sfondo. */
    private static final int KEY_START = 25;
    private static final double KEY_RANGE = 175.0;
    /** Un pixel e' un bordo sfumato solo se lo sfondo e' entro questa distanza: cosi' rossi e cremisi restano pieni. */
    private static final int EDGE_REACH = 4;
    /** Alpha oltre il quale un pixel conta come disegno nel calcolo dell'ingombro. */
    private static final int MIN_ALPHA = 16;
    /** Macchie isolate con meno pixel di cosi' sono rumore del disegno, non un pezzo. */
    private static final int MIN_SHAPE = 64;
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
        Texture mCell = key(mSheet, nCol * w, nRow * h, w, h);
        removeNoise(mCell);
        int x0 = w, y0 = h, x1 = -1, y1 = -1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (mCell.getPixel(x, y) >>> 24 <= MIN_ALPHA) continue;
                x0 = Math.min(x0, x);
                x1 = Math.max(x1, x);
                y0 = Math.min(y0, y);
                y1 = Math.max(y1, y);
            }
        }
        if (x1 < 0) return null;
        return new Piece(copy(mCell, x0, y0, x1 - x0 + 1, y1 - y0 + 1, 0, 0), nCol * w + x0, nRow * h + y0);
    }

    /** Cancella le macchie isolate piu' piccole di MIN_SHAPE: un solo pixel sporco sposterebbe l'ingombro e il perno. */
    private static void removeNoise(Texture t) {
        int w = t.getWidth();
        int[] mPixels = t.getPixels();
        boolean[] bSeen = new boolean[mPixels.length];
        int[] mShape = new int[mPixels.length];
        for (int nStart = 0; nStart < mPixels.length; nStart++) {
            if (bSeen[nStart] || mPixels[nStart] >>> 24 == 0) continue;
            // mShape contiene i pixel della macchia; quelli oltre i sono ancora da visitare.
            int nCount = 0;
            mShape[nCount++] = nStart;
            bSeen[nStart] = true;
            for (int i = 0; i < nCount; i++) {
                int p = mShape[i];
                int x = p % w;
                int[] mNeighbors = {x > 0 ? p - 1 : -1, x < w - 1 ? p + 1 : -1, p - w, p + w};
                for (int q : mNeighbors) {
                    if (q < 0 || q >= mPixels.length || bSeen[q] || mPixels[q] >>> 24 == 0) continue;
                    bSeen[q] = true;
                    mShape[nCount++] = q;
                }
            }
            if (nCount >= MIN_SHAPE) continue;
            for (int i = 0; i < nCount; i++) mPixels[mShape[i]] = 0;
        }
    }

    /** Rettangolo del foglio con il magenta reso trasparente e tolto dai bordi sfumati. */
    public static Texture key(Texture mSheet, int nX, int nY, int w, int h) {
        Texture mOut = new Texture(w, h);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int p = mSheet.getPixel(nX + x, nY + y);
                double a = 1.0 - Math.clamp((magenta(p) - KEY_START) / KEY_RANGE, 0.0, 1.0);
                if (a <= 0.02) continue;
                if (a < 1 && nearBackground(mSheet, nX + x, nY + y)) {
                    mOut.setPixel(x, y, cleanEdge(p, a));
                } else {
                    mOut.setPixel(x, y, 0xFF000000 | p);
                }
            }
        }
        return mOut;
    }

    private static int magenta(int p) {
        return Math.min(p >> 16 & 255, p & 255) - (p >> 8 & 255);
    }

    private static boolean nearBackground(Texture mSheet, int nX, int nY) {
        for (int y = nY - EDGE_REACH; y <= nY + EDGE_REACH; y++) {
            for (int x = nX - EDGE_REACH; x <= nX + EDGE_REACH; x++) {
                if (magenta(mSheet.getPixel(x, y)) >= KEY_START + KEY_RANGE) return true;
            }
        }
        return false;
    }

    /** Toglie la quota di magenta, limita il viola rimasto e premoltiplica. */
    private static int cleanEdge(int p, double a) {
        double r = Math.clamp(((p >> 16 & 255) - 252 * (1 - a)) / a, 0.0, 255.0);
        double g = Math.clamp(((p >> 8 & 255) - 3 * (1 - a)) / a, 0.0, 255.0);
        double b = Math.clamp(((p & 255) - 250 * (1 - a)) / a, 0.0, 255.0);
        double fLimit = Math.min(Math.min(r, b), g + 12);
        r = Math.min(r, Math.max(fLimit, g + 25));
        b = Math.min(b, fLimit);
        return (int) (a * 255) << 24 | (int) (r * a) << 16 | (int) (g * a) << 8 | (int) (b * a);
    }

    /** Copia un rettangolo in una texture nuova, con un margine trasparente a destra/sinistra e sotto. */
    static Texture copy(Texture mSource, int nX, int nY, int w, int h, int nSide, int nBottom) {
        Texture mOut = new Texture(w + 2 * nSide, h + nBottom);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) mOut.setPixel(x + nSide, y, mSource.getPixel(nX + x, nY + y));
        }
        return mOut;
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

    /** Riduce con media d'area (fattori fino a 1), lasciando 1 px trasparente attorno. */
    static Texture reduce(Texture mSource, double fScaleX, double fScaleY) {
        int w = (int) Math.ceil(mSource.getWidth() * fScaleX);
        int h = (int) Math.ceil(mSource.getHeight() * fScaleY);
        Texture mOut = new Texture(w + 2, h + 2);
        double[] fSum = new double[4];
        for (int y = 0; y < h; y++) {
            double y0 = y / fScaleY, y1 = (y + 1) / fScaleY;
            for (int x = 0; x < w; x++) {
                double x0 = x / fScaleX, x1 = (x + 1) / fScaleX;
                fSum[0] = fSum[1] = fSum[2] = fSum[3] = 0;
                for (int sy = (int) y0; sy < Math.min(y1, mSource.getHeight()); sy++) {
                    double fRow = Math.min(y1, sy + 1) - Math.max(y0, sy);
                    for (int sx = (int) x0; sx < Math.min(x1, mSource.getWidth()); sx++) {
                        double f = fRow * (Math.min(x1, sx + 1) - Math.max(x0, sx));
                        int p = mSource.getPixel(sx, sy);
                        for (int i = 0; i < 4; i++) fSum[i] += f * (p >>> (8 * i) & 255);
                    }
                }
                double fArea = (x1 - x0) * (y1 - y0);
                int p = 0;
                for (int i = 0; i < 4; i++) p |= (int) Math.min(255, fSum[i] / fArea + 0.5) << (8 * i);
                mOut.setPixel(x + 1, y + 1, p);
            }
        }
        return mOut;
    }
}
