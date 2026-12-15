package terrain;

/**********************************************************************************************
 * Interrogazioni geometriche sulla maschera: raggio singolo e ventaglio di raggi attorno a un
 * cerchio (design sez. 5.5). Solo calcolo, nessuno stato.
 */
public final class TerrainQuery {

    /** Passo di campionamento lungo un raggio (px). */
    public static final double STEP = 0.5;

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
        return march(m, x, y, fDirX / fLength, fDirY / fLength, fMaxDist);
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
        for (int i = 0; i * STEP <= fMaxDist; i++) {
            double d = i * STEP;
            if (m.isSolid((int) Math.floor(x + fX * d), (int) Math.floor(y + fY * d))) return d;
        }
        return Double.POSITIVE_INFINITY;
    }
}
