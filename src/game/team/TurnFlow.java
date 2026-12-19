package game.team;

import core.log.Log;
import core.log.LogCategory;
import ecs.World;
import ecs.systems.PhysicsEvents;
import ecs.systems.PhysicsQueries;

import java.util.List;
import java.util.Locale;

/**********************************************************************************************
 * Quando passa il turno (design M4, sez. 11): dopo lo sparo il personaggio non agisce piu' e il turno passa, una volta
 * sola, appena non ci sono piu' proiettili e tutti i corpi sono fermi, o comunque dopo l'attesa massima.
 * Le armi con piu' colpi lasciano una finestra di tempo per il successivo.
 */
public final class TurnFlow {

    public enum Phase {
        /** Non ha ancora sparato. */
        AIMING,
        /** Ha sparato e puo' ancora usare un altro colpo. */
        FIRED,
        /** Aspetta che tutto si fermi. */
        WAITING
    }

    /** Attesa massima con un proiettile ancora vivo, in multipli di fTimeout: un aereo impiega secondi ad attraversare la mappa. */
    private static final double PROJECTILE_FACTOR = 4.0;

    private final double fTimeout;
    private Phase mPhase = Phase.AIMING;
    private double fWindow = 0.0;
    private double fFlight = 0.0;
    private double fSettling = 0.0;


    /** @param fTimeout attesa massima perche' i corpi si fermino, dalla fine dell'ultimo proiettile (s) */
    public TurnFlow(double fTimeout) {
        this.fTimeout = fTimeout;
    }

    public Phase phase() {
        return this.mPhase;
    }

    /** Il personaggio di turno puo' muoversi e sparare. */
    public boolean canAct() {
        return this.mPhase != Phase.WAITING;
    }

    /**
     * Colpo partito.
     * @param bMoreShots l'arma ha altri colpi in questo turno
     * @param fWindow tempo per usarli (s)
     */
    public void onFired(boolean bMoreShots, double fWindow) {
        if (bMoreShots) {
            this.mPhase = Phase.FIRED;
            this.fWindow = fWindow;
        } else {
            this.startWaiting();
        }
    }

    /** Niente altri colpi (es. chi sparava non c'e' piu'); senza spari non cambia niente. */
    public void closeWindow() {
        if (this.mPhase == Phase.FIRED) this.startWaiting();
    }

    /** Avanza di uno step; true una sola volta, quando il turno deve passare. */
    public boolean update(double dt, boolean bSettled, boolean bProjectilesAlive) {
        if (this.mPhase == Phase.FIRED) {
            this.fWindow -= dt;
            if (this.fWindow <= 0) this.startWaiting();
            return false;
        }
        if (this.mPhase == Phase.AIMING) return false;
        if (bProjectilesAlive) this.fFlight += dt;
        else this.fSettling += dt;
        if (!bSettled || bProjectilesAlive) {
            if (this.fSettling < this.fTimeout && this.fFlight < PROJECTILE_FACTOR * this.fTimeout) return false;
            Log.warn(LogCategory.MATCH, String.format(Locale.ROOT, "Turno forzato dopo %.1f s: mondo non fermo", this.fFlight + this.fSettling));
        }
        this.reset();
        return true;
    }

    /**
     * Da chiamare dopo ogni step del mondo: chi cade fuori prima di sparare cede subito il turno, dopo lo sparo invece
     * il turno passa una volta sola, quando tutto e' fermo.
     * @param mEvents eventi fisici dello step
     * @return true se il turno e' passato perche' tutto e' fermo
     */
    public boolean advance(World w, Squads s, List<PhysicsEvents.Event> mEvents, boolean bProjectilesAlive, double dt) {
        s.onRemoved(mEvents, this.mPhase == Phase.AIMING);
        if (s.active() == null) this.closeWindow();
        if (!this.update(dt, PhysicsQueries.isSettled(w), bProjectilesAlive)) return false;
        s.next();
        return true;
    }

    /** Turno nuovo. */
    public void reset() {
        this.mPhase = Phase.AIMING;
    }

    private void startWaiting() {
        this.mPhase = Phase.WAITING;
        this.fFlight = 0.0;
        this.fSettling = 0.0;
    }
}
