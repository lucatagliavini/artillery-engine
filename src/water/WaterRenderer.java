package water;

import core.config.WaterSettings;
import graphics.renderer2d.Renderer2D;

/**********************************************************************************************
 * Disegno dell'acqua a due strati (design sez. 5.11), solo geometria:
 *  - posteriore: piu' scuro, rialzato e sfasato, disegnato prima del terreno;
 *  - anteriore: semitrasparente con gradiente verticale, cresta chiara e banda di riflesso,
 *    disegnato dopo i corpi (cio' che e' sommerso resta visibile, tinto).
 * Si disegna solo l'intervallo [x0, x1] inquadrato, campionato ogni columnSpacing.
 */
public final class WaterRenderer {

    private static final double BACK_OFFSET = -16.0;
    private static final double BACK_PHASE = 2.1;
    private static final double BACK_SPRING_SCALE = 0.55;

    private final WaterSurface mWater;
    private final WaterSettings mSettings;
    private final double fMapHeight;
    private double[] mXs = new double[0];
    private double[] mYs = new double[0];


    public WaterRenderer(WaterSurface mWater, WaterSettings mSettings, double fMapHeight) {
        this.mWater = mWater;
        this.mSettings = mSettings;
        this.fMapHeight = fMapHeight;
    }

    /** Strato posteriore, da disegnare prima del terreno. */
    public void drawBack(Renderer2D r, double fX0, double fX1, double fBottom) {
        int n = this.sample(fX0, fX1, true);
        this.closePolygon(n, fBottom);
        r.setFillColor(this.mSettings.colorBack());
        r.fillPolygon(this.mXs, this.mYs);
        r.setStrokeColor(this.mSettings.colorHighlight());
        r.setStrokeWidth(1.5);
        r.drawPolyline(trim(this.mXs, n), trim(this.mYs, n));
    }

    /** Strato anteriore, da disegnare dopo terreno, corpi e bolle. */
    public void drawFront(Renderer2D r, double fX0, double fX1, double fBottom) {
        int n = this.sample(fX0, fX1, false);
        double[] mCrestX = trim(this.mXs, n), mCrestY = trim(this.mYs, n);
        this.closePolygon(n, fBottom);
        int iTop = this.mSettings.colorTop(), iBottom = this.mSettings.colorBottom();
        r.setFillVerticalGradient(this.mWater.restY() - 20.0, Math.max(this.fMapHeight, this.mWater.restY() + 1.0),
                new double[]{0.0, 0.35, 1.0}, new int[]{iTop, average(iTop, iBottom), iBottom});
        r.fillPolygon(this.mXs, this.mYs);
        // Banda di riflesso poco sotto la cresta, poi la cresta.
        double[] mBandY = new double[n];
        for (int i = 0; i < n; i++) mBandY[i] = mCrestY[i] + 6.0;
        r.setStrokeColor(this.mSettings.colorHighlight());
        r.setStrokeWidth(5.0);
        r.drawPolyline(mCrestX, mBandY);
        r.setStrokeColor(this.mSettings.colorCrest());
        r.setStrokeWidth(2.0);
        r.drawPolyline(mCrestX, mCrestY);
    }

    // ---------------------------------------------------------------

    /** Campiona la superficie in [x0, x1]; lascia 2 posti per chiudere il poligono. */
    private int sample(double fX0, double fX1, boolean bBack) {
        double fStep = this.mWater.columnSpacing();
        double fStart = Math.max(0.0, Math.floor(fX0 / fStep) * fStep - fStep);
        double fEnd = Math.min(this.mWater.width(), Math.ceil(fX1 / fStep) * fStep + fStep);
        int n = Math.max(2, (int) Math.ceil((fEnd - fStart) / fStep) + 1);
        if (this.mXs.length != n + 2) {
            this.mXs = new double[n + 2];
            this.mYs = new double[n + 2];
        }
        for (int i = 0; i < n; i++) {
            double x = Math.min(fEnd, fStart + i * fStep);
            this.mXs[i] = x;
            this.mYs[i] = bBack
                    ? this.mWater.restY() + BACK_OFFSET + BACK_SPRING_SCALE * this.mWater.springOffset(x) + this.mWater.ambientOffset(x, BACK_PHASE)
                    : this.mWater.surfaceY(x);
        }
        return n;
    }

    private void closePolygon(int n, double fBottom) {
        double fY = Math.max(fBottom, this.fMapHeight);
        this.mXs[n] = this.mXs[n - 1];
        this.mYs[n] = fY;
        this.mXs[n + 1] = this.mXs[0];
        this.mYs[n + 1] = fY;
    }

    private static double[] trim(double[] mValues, int n) {
        double[] mOut = new double[n];
        System.arraycopy(mValues, 0, mOut, 0, n);
        return mOut;
    }

    private static int average(int a, int b) {
        int nA = (((a >>> 24) & 0xFF) + ((b >>> 24) & 0xFF)) / 2;
        int nR = (((a >> 16) & 0xFF) + ((b >> 16) & 0xFF)) / 2;
        int nG = (((a >> 8) & 0xFF) + ((b >> 8) & 0xFF)) / 2;
        int nB = ((a & 0xFF) + (b & 0xFF)) / 2;
        return (nA << 24) | (nR << 16) | (nG << 8) | nB;
    }
}
