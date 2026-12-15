package terrain;

/**********************************************************************************************
 * Interrogazioni geometriche sulla maschera: raggio singolo e ventaglio di raggi attorno a un
 * cerchio (design sez. 5.5). Solo calcolo, nessuno stato.
 */
public final class TerrainQuery {

    /** Passo di campionamento lungo un raggio (px). */
    public static final double STEP = 0.5;
    /** Dimezzamenti dell'intervallo del colpo: errore finale STEP / 2^8, circa 0.002 px. */
    private static final int REFINE_STEPS = 8;

    /**
     * Contatto trovato da un ventaglio.
     * @param nx normale x (unitaria, dal solido verso il corpo)
     * @param ny normale y
     * @param minDist distanza minima dal centro a una cella solida
     * @param hits raggi che hanno colpito
     */
    public record Contact(double nx, double ny, double minDist, int hits) {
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
     * Raggi distribuiti su un arco centrato sulla direzione, lunghi radius + extra.
     * Normale = opposto della media delle direzioni colpite, pesate per quanto il solido entra nel
     * raggio (normali piu' regolari su superfici a gradini); se si annulla (corpo immerso) verso l'alto.
     * @param fArc ampiezza dell'arco (PI = semicirconferenza, 2 PI = cerchio intero)
     * @return null se nessun raggio colpisce
     */
    public static Contact fan(TerrainMask m, double x, double y, double fRadius,
                              double fDirX, double fDirY, double fArc, int nRays, double fExtra) {
        boolean bFull = fArc >= 2.0 * Math.PI - 1e-9;
        double fBase = Math.atan2(fDirY, fDirX);
        double fStart = bFull ? fBase : fBase - fArc / 2.0;
        double fStep = fArc / (bFull ? nRays : nRays - 1);
        double fSumX = 0.0, fSumY = 0.0, fSumWeight = 0.0, fMin = Double.POSITIVE_INFINITY;
        int nHits = 0;
        for (int i = 0; i < nRays; i++) {
            double fAngle = fStart + i * fStep;
            double fX = Math.cos(fAngle), fY = Math.sin(fAngle);
            double fDist = march(m, x, y, fX, fY, fRadius + fExtra);
            if (fDist == Double.POSITIVE_INFINITY) continue;
            nHits++;
            double fWeight = fRadius + fExtra - fDist + STEP;
            fSumX += fX * fWeight;
            fSumY += fY * fWeight;
            fSumWeight += fWeight;
            fMin = Math.min(fMin, fDist);
        }
        if (nHits == 0) return null;
        double fLength = Math.sqrt(fSumX * fSumX + fSumY * fSumY);
        if (fLength / fSumWeight < 1e-6) return new Contact(0.0, -1.0, fMin, nHits);
        return new Contact(-fSumX / fLength, -fSumY / fLength, fMin, nHits);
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

    /** Bisezione tra un punto libero e uno solido: senza, i corpi fermi tremano per l'errore di mezzo pixel. */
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
