package terrain;

import math.Vector2D;

/**********************************************************************************************
 * Interrogazioni geometriche sulla maschera (design sez. 5.5): raggio singolo, contatto di un cerchio
 * e avanzamento massimo di un cerchio. Le ultime due sono esatte: considerano ogni cella vicina come un
 * quadrato pieno, quindi nemmeno una punta larga 1 px passa inosservata. Solo calcolo, nessuno stato.
 */
public final class TerrainQuery {

    /** Passo di campionamento lungo un raggio (px). */
    public static final double STEP = 0.5;
    /** Dimezzamenti dell'intervallo del colpo: errore finale STEP / 2^8, circa 0.002 px. */
    private static final int REFINE_STEPS = 8;

    /**
     * Contatto di un cerchio col terreno.
     * @param nx normale x (unitaria, dal solido verso il corpo), mediata sui raggi
     * @param ny normale y
     * @param minDist distanza dal centro alla cella solida piu' vicina
     * @param nearX direzione unitaria dalla cella piu' vicina al centro; nulla se il centro e' dentro la roccia
     * @param nearY come nearX
     */
    public record Contact(double nx, double ny, double minDist, double nearX, double nearY) {
    }


    private TerrainQuery() {
    }

    /** Distanza della prima cella solida lungo la direzione; POSITIVE_INFINITY se nessuna entro fMaxDist. */
    public static double raycast(TerrainMask m, double x, double y, double fDirX, double fDirY, double fMaxDist) {
        double fLength = Math.sqrt(fDirX * fDirX + fDirY * fDirY);
        if (!Double.isFinite(fLength) || fLength == 0.0) return Double.POSITIVE_INFINITY;
        if (!Double.isFinite(x) || !Double.isFinite(y)) return Double.POSITIVE_INFINITY;
        // Oltre la mappa non c'e' altro da incontrare: limita anche le lunghezze infinite.
        double fReach = Math.abs(x) + Math.abs(y) + m.width() + m.height();
        return march(m, x, y, fDirX / fLength, fDirY / fLength, Math.min(fMaxDist, fReach));
    }

    /**
     * Contatto col terreno entro radius + extra dal centro. Distanza e cella piu' vicina sono esatte. La normale
     * viene da raggi a direzioni fisse tutto attorno: opposto della media di quelli che colpiscono, pesati
     * per quanto il solido entra nel raggio. I gradini di 1 px si fondono cosi' in una pendenza regolare e
     * sul piano la normale e' dritta; rivolgere i raggi alla velocita' la inclinerebbe, cioe' un attrito fantasma.
     * Se nessun raggio vede la cella (punta sottile) vale la direzione esatta; se la media si annulla (corpo
     * immerso) la normale punta verso l'alto.
     * @return null se nessuna cella e' abbastanza vicina
     */
    public static Contact touch(TerrainMask m, double x, double y, double fRadius, double fExtra, int nRays) {
        double fReach = fRadius + fExtra, fMin2 = fReach * fReach, fNearX = 0.0, fNearY = 0.0;
        boolean bFound = false;
        int nX1 = (int) Math.floor(x + fReach), nY1 = (int) Math.floor(y + fReach);
        for (int j = (int) Math.floor(y - fReach); j <= nY1; j++) {
            double dy = toCell(y, j);
            for (int i = (int) Math.floor(x - fReach); i <= nX1; i++) {
                double dx = toCell(x, i), d2 = dx * dx + dy * dy;
                if (d2 >= fMin2 || !m.isSolid(i, j)) continue;
                bFound = true;
                fMin2 = d2;
                fNearX = -dx;
                fNearY = -dy;
            }
        }
        if (!bFound) return null;
        double fMin = Math.sqrt(fMin2);
        if (fMin > 0.0) {
            fNearX /= fMin;
            fNearY /= fMin;
        }
        double fSumX = 0.0, fSumY = 0.0, fSumWeight = 0.0;
        for (int i = 0; i < nRays; i++) {
            double fAngle = Math.PI / 2.0 + i * 2.0 * Math.PI / nRays, fX = Math.cos(fAngle), fY = Math.sin(fAngle);
            double fDist = march(m, x, y, fX, fY, fReach);
            if (fDist == Double.POSITIVE_INFINITY) continue;
            double fWeight = fReach - fDist + STEP;
            fSumX += fX * fWeight;
            fSumY += fY * fWeight;
            fSumWeight += fWeight;
        }
        if (fSumWeight == 0.0) return new Contact(fNearX, fNearY, fMin, fNearX, fNearY);
        double fLength = Math.hypot(fSumX, fSumY);
        if (fLength / fSumWeight < 1e-6) return new Contact(0.0, -1.0, fMin, fNearX, fNearY);
        return new Contact(-fSumX / fLength, -fSumY / fLength, fMin, fNearX, fNearY);
    }

    /**
     * Strada che un cerchio percorre in direzione (dx, dy), unitaria, prima di toccare una cella solida.
     * Non contano le celle da cui si sta allontanando o lungo cui scorre.
     * @return al massimo fMaxDist se c'e' un urto, altrimenti POSITIVE_INFINITY
     */
    public static double sweep(TerrainMask m, double x, double y, double fRadius, double dx, double dy, double fMaxDist) {
        double fBest = Double.POSITIVE_INFINITY, fEndX = x + dx * fMaxDist, fEndY = y + dy * fMaxDist;
        int nX0 = (int) Math.floor(Math.min(x, fEndX) - fRadius), nX1 = (int) Math.floor(Math.max(x, fEndX) + fRadius);
        int nY0 = (int) Math.floor(Math.min(y, fEndY) - fRadius), nY1 = (int) Math.floor(Math.max(y, fEndY) + fRadius);
        for (int j = nY0; j <= nY1; j++) {
            for (int i = nX0; i <= nX1; i++) {
                if (m.isSolid(i, j)) fBest = Math.min(fBest, sweepCell(i - x, j - y, fRadius, dx, dy));
            }
        }
        return fBest <= fMaxDist ? fBest : Double.POSITIVE_INFINITY;
    }

    /**
     * Cella che impedisce a un cerchio a contatto di andare in direzione (dx, dy): tra quelle entro
     * fRadius + fExtra, la piu' opposta al moto. Non sempre e' la piu' vicina: in una fessura si toccano due pareti.
     * @return direzione unitaria dalla cella al centro, null se la strada e' libera
     */
    public static Vector2D blocker(TerrainMask m, double x, double y, double fRadius, double fExtra, double dx, double dy) {
        double fReach = fRadius + fExtra, fWorst = 1e-9;
        Vector2D vNormal = null;
        int nX1 = (int) Math.floor(x + fReach), nY1 = (int) Math.floor(y + fReach);
        for (int j = (int) Math.floor(y - fReach); j <= nY1; j++) {
            double cy = toCell(y, j);
            for (int i = (int) Math.floor(x - fReach); i <= nX1; i++) {
                double cx = toCell(x, i), d2 = cx * cx + cy * cy;
                if (d2 >= fReach * fReach || d2 == 0.0 || !m.isSolid(i, j)) continue;
                double d = Math.sqrt(d2), fInto = (cx * dx + cy * dy) / d;
                if (fInto <= fWorst) continue;
                fWorst = fInto;
                vNormal = new Vector2D(-cx / d, -cy / d);
            }
        }
        return vNormal;
    }

    /** Vero se c'e' una cella solida piu' in basso del centro entro fRadius + fExtra. */
    public static boolean supported(TerrainMask m, double x, double y, double fRadius, double fExtra) {
        double fReach = fRadius + fExtra;
        int nX1 = (int) Math.floor(x + fReach);
        for (int j = (int) Math.floor(y + fReach); j > y; j--) {
            double dy = toCell(y, j);
            for (int i = (int) Math.floor(x - fReach); i <= nX1; i++) {
                double dx = toCell(x, i);
                if (dx * dx + dy * dy < fReach * fReach && m.isSolid(i, j)) return true;
            }
        }
        return false;
    }

    /** Urto di un cerchio centrato nell'origine contro la cella con angolo (cx, cy) e lato 1. */
    private static double sweepCell(double cx, double cy, double r, double dx, double dy) {
        double px = Math.max(cx, Math.min(0.0, cx + 1.0)), py = Math.max(cy, Math.min(0.0, cy + 1.0));
        // La cella e' convessa: se la direzione non va verso il suo punto piu' vicino, non puo' esserci urto.
        double fToward = px * dx + py * dy;
        if (fToward <= 1e-12) return Double.POSITIVE_INFINITY;
        if (px * px + py * py <= r * r) return 0.0;
        double fBest = Double.POSITIVE_INFINITY;
        if (dx != 0.0) {
            double t = ((dx > 0 ? cx - r : cx + 1.0 + r)) / dx, h = t * dy;
            if (t >= 0 && h >= cy && h <= cy + 1.0) fBest = t;
        }
        if (dy != 0.0) {
            double t = ((dy > 0 ? cy - r : cy + 1.0 + r)) / dy, h = t * dx;
            if (t >= 0 && h >= cx && h <= cx + 1.0) fBest = Math.min(fBest, t);
        }
        for (int k = 0; k < 4; k++) {
            double qx = cx + (k & 1), qy = cy + (k >> 1), b = qx * dx + qy * dy, fDisc = b * b - (qx * qx + qy * qy - r * r);
            // fDisc nullo = sfiorato: chi scorre a filo del terreno non urta gli spigoli delle celle.
            if (b <= 0 || fDisc < 1e-9) continue;
            double t = b - Math.sqrt(fDisc);
            if (t >= 0) fBest = Math.min(fBest, t);
        }
        return fBest;
    }

    /** Distanza con segno, su un asse, da v al punto piu' vicino della cella [n, n+1]. */
    private static double toCell(double v, int n) {
        return n > v ? n - v : n + 1 < v ? n + 1 - v : 0.0;
    }

    private static double march(TerrainMask m, double x, double y, double fX, double fY, double fMaxDist) {
        double fFree = 0.0;
        for (int i = 0; ; i++) {
            double d = Math.min(i * STEP, fMaxDist);
            if (solidAt(m, x + fX * d, y + fY * d)) return d == 0.0 ? 0.0 : refine(m, x, y, fX, fY, fFree, d);
            if (!(d < fMaxDist)) return Double.POSITIVE_INFINITY;
            fFree = d;
        }
    }

    /** Bisezione tra un punto libero e uno solido: senza, la normale oscilla per l'errore di mezzo pixel. */
    private static double refine(TerrainMask m, double x, double y, double fX, double fY, double fFree, double fSolid) {
        for (int i = 0; i < REFINE_STEPS; i++) {
            double fMid = (fFree + fSolid) / 2.0;
            if (solidAt(m, x + fX * fMid, y + fY * fMid)) fSolid = fMid;
            else fFree = fMid;
        }
        return fSolid;
    }

    private static boolean solidAt(TerrainMask m, double x, double y) {
        return m.isSolid((int) Math.floor(x), (int) Math.floor(y));
    }
}
