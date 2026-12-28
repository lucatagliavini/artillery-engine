package graphics.sprite;

import graphics.Texture;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**********************************************************************************************
 * Ritaglio comune degli sprite (personaggi, armi, esplosioni): dal disegno su fondo magenta a pezzi trasparenti,
 * in ARGB premoltiplicato. Trova da solo i pezzi di un foglio (es. i fotogrammi di un'animazione) e li riduce di scala.
 */
public final class SpriteCutter {

    /** Pezzo ritagliato e posizione del suo angolo nel foglio. */
    public record Cut(Texture texture, int x, int y) {}

    /** Differenza min(r,b)-g del magenta: sotto KEY_START e' disegno, da KEY_START + KEY_RANGE in su e' sfondo. */
    private static final int KEY_START = 25;
    private static final double KEY_RANGE = 175.0;
    /** Un pixel e' un bordo sfumato solo se lo sfondo e' entro questa distanza: cosi' rossi e cremisi restano pieni. */
    private static final int EDGE_REACH = 4;
    /** Alpha oltre il quale un pixel conta come disegno nel calcolo dell'ingombro. */
    private static final int MIN_ALPHA = 16;
    /** Macchie isolate con meno pixel di cosi' sono rumore del disegno, non un pezzo. */
    private static final int MIN_SHAPE = 64;


    private SpriteCutter() {
    }

    /** Rettangolo del foglio senza magenta e senza macchie, rifilato sull'ingombro; null se vuoto. */
    public static Cut trim(Texture mSheet, int nX, int nY, int w, int h) {
        Texture mCell = key(mSheet, nX, nY, w, h);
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
        return new Cut(copy(mCell, x0, y0, x1 - x0 + 1, y1 - y0 + 1, 0, 0), nX + x0, nY + y0);
    }

    /**
     * Pezzi separati dal magenta, per righe (dall'alto) e in ogni riga da sinistra. Due pezzi stanno nella stessa riga
     * se il centro dista da quello del primo della riga meno di meta' dell'altezza del piu' alto.
     */
    public static List<Cut> pieces(Texture mSheet) {
        int w = mSheet.getWidth(), h = mSheet.getHeight();
        Texture mKeyed = key(mSheet, 0, 0, w, h);
        removeNoise(mKeyed);
        List<int[]> mBoxes = boxes(mKeyed);
        mBoxes.sort(Comparator.comparingDouble(b -> (b[1] + b[3]) / 2.0));
        List<Cut> mOut = new ArrayList<>();
        int i = 0;
        while (i < mBoxes.size()) {
            double fFirst = (mBoxes.get(i)[1] + mBoxes.get(i)[3]) / 2.0;
            int nTallest = mBoxes.get(i)[3] - mBoxes.get(i)[1] + 1;
            int j = i + 1;
            while (j < mBoxes.size()) {
                int[] b = mBoxes.get(j);
                int nTall = Math.max(nTallest, b[3] - b[1] + 1);
                if ((b[1] + b[3]) / 2.0 - fFirst > nTall / 2.0) break;
                nTallest = nTall;
                j++;
            }
            List<int[]> mRow = new ArrayList<>(mBoxes.subList(i, j));
            mRow.sort(Comparator.comparingInt(b -> b[0]));
            for (int[] b : mRow) mOut.add(new Cut(copy(mKeyed, b[0], b[1], b[2] - b[0] + 1, b[3] - b[1] + 1, 0, 0), b[0], b[1]));
            i = j;
        }
        return mOut;
    }

    /** Ingombri {x0, y0, x1, y1} delle macchie visibili (8 vicini). */
    private static List<int[]> boxes(Texture t) {
        int w = t.getWidth();
        int[] mPixels = t.getPixels();
        boolean[] bSeen = new boolean[mPixels.length];
        int[] mStack = new int[mPixels.length];
        List<int[]> mBoxes = new ArrayList<>();
        for (int nStart = 0; nStart < mPixels.length; nStart++) {
            if (bSeen[nStart] || mPixels[nStart] >>> 24 <= MIN_ALPHA) continue;
            int[] b = {w, Integer.MAX_VALUE, -1, -1};
            int nTop = 0;
            mStack[nTop++] = nStart;
            bSeen[nStart] = true;
            while (nTop > 0) {
                int p = mStack[--nTop];
                int x = p % w, y = p / w;
                b[0] = Math.min(b[0], x);
                b[1] = Math.min(b[1], y);
                b[2] = Math.max(b[2], x);
                b[3] = Math.max(b[3], y);
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int nx = x + dx, ny = y + dy, q = ny * w + nx;
                        if (nx < 0 || nx >= w || q < 0 || q >= mPixels.length || bSeen[q] || mPixels[q] >>> 24 <= MIN_ALPHA) continue;
                        bSeen[q] = true;
                        mStack[nTop++] = q;
                    }
                }
            }
            mBoxes.add(b);
        }
        return mBoxes;
    }

    /** Cancella le macchie isolate piu' piccole di MIN_SHAPE: un solo pixel sporco sposterebbe l'ingombro e il perno. */
    public static void removeNoise(Texture t) {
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
    public static Texture copy(Texture mSource, int nX, int nY, int w, int h, int nSide, int nBottom) {
        Texture mOut = new Texture(w + 2 * nSide, h + nBottom);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) mOut.setPixel(x + nSide, y, mSource.getPixel(nX + x, nY + y));
        }
        return mOut;
    }

    /** Colora i pixel neutri chiari (grigio del manichino = 203) con il colore dato, conservando le ombre. */

    /** Riduce con media d'area (fattori fino a 1), lasciando 1 px trasparente attorno. */
    public static Texture scaled(Texture mSource, double fScaleX, double fScaleY) {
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
