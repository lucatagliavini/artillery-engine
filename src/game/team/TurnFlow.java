package game.team;

import core.log.Log;
import core.log.LogCategory;
import ecs.World;
import ecs.systems.PhysicsEvents;
import ecs.systems.PhysicsQueries;
import game.character.CharacterCommand;
import game.character.Tumble;
import game.damage.Graves;

import java.util.List;
import java.util.Locale;

/**********************************************************************************************
 * Quando passa il turno (design M4, sez. 11): dopo lo sparo il personaggio non agisce piu' e il turno passa, una volta
 * sola, appena non ci sono piu' proiettili, tutti i corpi sono fermi e nessuno si sta rialzando, o comunque dopo l'attesa massima.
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

    /** Attesa minima con un proiettile ancora vivo (s), anche con fTimeout corto: l'aereo ne impiega circa 7. */
    private static final double MIN_FLIGHT = 20.0;
    /** Dallo sparo al cambio di turno passa almeno questo tempo (s): la fiammata si vede tutta. */
    private static final double MIN_WAIT = 0.2;

    private final double fTimeout;
    private Phase mPhase = Phase.AIMING;
    private double fWindow = 0.0;
    private double fFlight = 0.0;
    private double fSettling = 0.0;
    /** Tempo dall'ultimo sparo, o dalla morte di chi gioca (s). */
    private double fSinceShot = 0.0;


    /** @param fTimeout attesa massima perche' i corpi si fermino, dalla fine dell'ultimo proiettile (s) */
    public TurnFlow(double fTimeout) {
        this.fTimeout = fTimeout;
    }

    public Phase phase() {
        return this.mPhase;
    }

    /** Il personaggio di turno puo' sparare. */
    public boolean canAct() {
        return this.mPhase != Phase.WAITING;
    }

    /** Secondi rimasti per il colpo successivo; NaN se non si sta aspettando. */
    public double windowLeft() {
        return this.mPhase == Phase.FIRED ? Math.max(0, this.fWindow) : Double.NaN;
    }

    /** Cio' che resta del comando di movimento del personaggio di turno: dal primo sparo in poi mira soltanto. */
    public CharacterCommand allowed(CharacterCommand c) {
        return this.mPhase == Phase.AIMING ? c : c.still();
    }

    /**
     * Colpo partito.
     * @param bMoreShots l'arma ha altri colpi in questo turno
     * @param fWindow tempo per usarli (s)
     */
    public void onFired(boolean bMoreShots, double fWindow) {
        this.fSinceShot = 0.0;
        if (bMoreShots) {
            this.mPhase = Phase.FIRED;
            this.fWindow = fWindow;
        } else {
            this.startWaiting();
        }
    }

    /** Chi gioca e' morto o non c'e' piu': niente altri colpi, il turno passa appena tutto e' fermo. */
    public void interrupt() {
        if (this.mPhase == Phase.WAITING) return;
        this.fSinceShot = 0.0;
        this.startWaiting();
    }

    /** Avanza di uno step; true una sola volta, quando il turno deve passare. */
    public boolean update(double dt, boolean bSettled, boolean bProjectilesAlive) {
        this.fSinceShot += dt;
        if (this.mPhase == Phase.FIRED) {
            this.fWindow -= dt;
            if (this.fWindow <= 0) this.startWaiting();
            return false;
        }
        if (this.mPhase == Phase.AIMING) return false;
        if (bProjectilesAlive) this.fFlight += dt;
        else this.fSettling += dt;
        if (!bSettled || bProjectilesAlive) {
            if (this.fSettling < this.fTimeout && this.fFlight < Math.max(MIN_FLIGHT, PROJECTILE_FACTOR * this.fTimeout)) return false;
            Log.warn(LogCategory.MATCH, String.format(Locale.ROOT, "Turno forzato dopo %.1f s: mondo non fermo", this.fFlight + this.fSettling));
        } else if (this.fSinceShot < MIN_WAIT) {
            return false;
        }
        this.reset();
        return true;
    }

    /**
     * Da chiamare dopo ogni step del mondo: chi cade fuori prima di sparare cede subito il turno, dopo lo sparo invece
     * il turno passa una volta sola, quando tutto e' fermo. Lo stesso se chi gioca muore. Al cambio i morti diventano lapidi.
     * @param mEvents eventi fisici dello step
     * @return true se il turno e' passato, in uno dei due modi
     */
    public boolean advance(World w, Squads s, List<PhysicsEvents.Event> mEvents, boolean bProjectilesAlive, double dt) {
        if (s.onRemoved(mEvents, this.mPhase == Phase.AIMING)) return true;
        if (s.activeLost()) this.interrupt();
        if (!this.update(dt, PhysicsQueries.isSettled(w) && !Tumble.anyRising(w), bProjectilesAlive)) return false;
        Graves.bury(w, s::color);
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
