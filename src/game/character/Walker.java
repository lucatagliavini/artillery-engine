package game.character;

import math.Vector2D;
import terrain.TerrainMask;
import terrain.TerrainQuery;

/**********************************************************************************************
 * Camminata di un cerchio sulla maschera (design sez. 5.6), senza passare dalla fisica. Una sola regola per
 * gradini e pendenze: si sale al massimo fMaxStep px ogni raggio di strada. Solo calcolo, nessuno stato.
 */
public final class Walker {

    public enum Result {
        /** Spostato e appoggiato a terra. */
        MOVED,
        /** Muro, gradino o pendenza troppo alti, o soffitto troppo basso: posizione invariata. */
        BLOCKED,
        /** Spostato, ma sotto non c'e' piu' terreno. */
        FALLING
    }

    /** Aria tra corpo e terreno (px), come nella fisica: un corpo appoggiato non conta come compenetrato. */
    private static final double SKIN = 0.01;


    private Walker() {
    }

    /**
     * Un passo in orizzontale.
     * @param vPos centro del cerchio, aggiornato se il passo riesce
     * @param nDir -1 sinistra, 1 destra
     * @param fDistance lunghezza del passo (px)
     * @param fMaxStep salita massima per ogni raggio di strada (px)
     */
    public static Result step(TerrainMask m, Vector2D vPos, double r, int nDir, double fDistance, double fMaxStep) {
        double y = vPos.getY();
        // La sonda guarda un raggio piu' avanti: il cerchio rotola su uno spigolo un po' per volta, quindi
        // dal solo passo corrente un muro e un gradino basso sembrano uguali.
        if (Double.isNaN(freeHeight(m, vPos.getX() + nDir * r, y, r, fMaxStep))) return Result.BLOCKED;
        double x = vPos.getX() + nDir * fDistance, fRaised = freeHeight(m, x, y, r, fMaxStep);
        if (Double.isNaN(fRaised)) return Result.BLOCKED;
        // Si riappoggia: annulla l'alzata in eccesso e segue le discese.
        double fDown = y - fRaised + 2.0 * fDistance + 1.0;
        double fHit = TerrainQuery.sweep(m, x, fRaised, r, 0.0, 1.0, fDown + SKIN);
        if (fHit == Double.POSITIVE_INFINITY) {
            vPos.set(x, fRaised);
            return Result.FALLING;
        }
        vPos.set(x, fRaised + Math.max(0.0, fHit - SKIN));
        return Result.MOVED;
    }

    /** Prima quota libera salendo da y a passi di 1 px, al massimo di fMaxStep; NaN se non c'e'. */
    private static double freeHeight(TerrainMask m, double x, double y, double r, double fMaxStep) {
        for (double fUp = 0.0; ; fUp = Math.min(fUp + 1.0, fMaxStep)) {
            if (isFree(m, x, y - fUp, r)) return y - fUp;
            if (fUp >= fMaxStep) return Double.NaN;
        }
    }

    private static boolean isFree(TerrainMask m, double x, double y, double r) {
        return TerrainQuery.touch(m, x, y, r, 0.0, 0) == null;
    }
}
