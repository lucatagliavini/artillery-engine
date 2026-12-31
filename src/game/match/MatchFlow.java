package game.match;

import core.log.Log;
import core.log.LogCategory;
import ecs.World;
import ecs.systems.PhysicsEvents;
import ecs.systems.PhysicsQueries;
import game.character.Tumble;
import game.damage.Graves;
import game.team.Squads;
import game.team.TurnFlow;

import java.util.List;
import java.util.Random;
import java.util.function.DoubleConsumer;
import java.util.function.IntUnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**********************************************************************************************
 * Fasi della partita (design M5, sez. 7): caduta, presentazione, turni a tempo, fine. Decide quando si puo' agire e chi
 * tocca; quando tutto e' fermo dopo uno sparo lo dice TurnFlow. Non conosce la grafica: chi disegna legge la fase.
 */
public final class MatchFlow {

    public enum Phase {
        /** Le squadre cadono dall'alto. */
        CADUTA,
        /** Si mostrano squadra e mappa, finche' chi le mostra non chiama introDone. */
        PRESENTAZIONE,
        /** Chi e' di turno si muove, mira e spara. */
        TURNO,
        /** Il turno e' finito, si aspetta che tutto si fermi. */
        ASSESTAMENTO,
        /** Lapidi, pausa se e' morto qualcuno, vittoria o prossimo. */
        FINE_TURNO,
        /** C'e' un vincitore, o un pareggio. */
        FINE_PARTITA
    }

    private final Squads mSquads;
    private final TurnFlow mTurn;
    private MatchRules mRules;
    private final Random mWindRandom;
    private final DoubleConsumer mWind;
    private final IntUnaryOperator mDealt;
    private final double fSettleTimeout;
    private Phase mPhase = Phase.CADUTA;
    /** Tempo trascorso nella fase (s). */
    private double fPhaseTime = 0.0;
    private double fTimeLeft;
    /** Nessuno ha ancora giocato. */
    private boolean bFirst = true;
    /** Vivi all'ultima fine di turno: se ora sono meno, e' morto qualcuno. */
    private int nAlive;
    private double fPause = 0.0;
    private int nWinner = -1;


    /**
     * @param fSettleTimeout attesa massima perche' la caduta finisca (s)
     * @param nSeed seed dei venti: stessa mappa, stessi venti
     * @param mWind riceve il vento di ogni turno
     * @param mDealt danni fatti finora da una squadra alle altre
     */
    public MatchFlow(Squads mSquads, TurnFlow mTurn, MatchRules mRules, double fSettleTimeout, long nSeed, DoubleConsumer mWind,
                     IntUnaryOperator mDealt) {
        this.mSquads = mSquads;
        this.mTurn = mTurn;
        this.mRules = mRules;
        this.fSettleTimeout = fSettleTimeout;
        this.mWindRandom = new Random(nSeed);
        this.mWind = mWind;
        this.mDealt = mDealt;
        this.fTimeLeft = mRules.turnTime();
        this.nAlive = this.countAlive();
        mTurn.hold();
    }

    public Phase phase() {
        return this.mPhase;
    }

    /** Secondi rimasti nel turno; fermo dal primo sparo. */
    public double timeLeft() {
        return this.fTimeLeft;
    }

    /**
     * Da chiamare dopo ogni step del mondo.
     * @param mEvents eventi fisici dello step
     * @param bProjectiles ci sono proiettili o aerei in volo
     * @param bInfiniteTime trucco: il tempo non scorre
     * @return true nello step in cui comincia un turno
     */
    public boolean step(World w, List<PhysicsEvents.Event> mEvents, boolean bProjectiles, boolean bInfiniteTime, double dt) {
        this.fPhaseTime += dt;
        switch (this.mPhase) {
            case CADUTA -> {
                this.mSquads.onRemoved(mEvents);
                if (!settled(w) && this.fPhaseTime < this.fSettleTimeout) return false;
                this.endTurn(w);
                return this.afterPause();
            }
            case TURNO, ASSESTAMENTO -> {
                if (this.mTurn.phase() == TurnFlow.Phase.AIMING) this.runClock(bInfiniteTime, dt);
                if (this.mTurn.advance(w, this.mSquads, mEvents, bProjectiles, bInfiniteTime, dt)) {
                    this.mTurn.hold();
                    this.endTurn(w);
                    return this.afterPause();
                }
                if (this.mPhase == Phase.TURNO && !this.mTurn.canAct()) this.enter(Phase.ASSESTAMENTO);
                return false;
            }
            case FINE_TURNO -> {
                this.mSquads.onRemoved(mEvents);
                return this.afterPause();
            }
            default -> {
                this.mSquads.onRemoved(mEvents);
                return false;
            }
        }
    }

    /** La presentazione e' finita: comincia il primo turno. */
    public void introDone() {
        if (this.mPhase == Phase.PRESENTAZIONE) this.startTurn();
    }

    /** Passa subito al prossimo; solo durante un turno. @return true se e' passato */
    public boolean skipTurn() {
        if (this.mPhase != Phase.TURNO) return false;
        this.mSquads.next();
        this.startTurn();
        return true;
    }

    /** Indice della squadra che ha vinto; -1 = pareggio, o partita non finita. */
    public int winner() {
        return this.nWinner;
    }

    /** Cambia le regole a partita in corso; il turno in corso conserva tempo e vento. */
    public void setRules(MatchRules r) {
        this.mRules = r;
    }

    // ---------------------------------------------------------------

    private void runClock(boolean bInfiniteTime, double dt) {
        // Non resta nessuno da far giocare: si passa oltre.
        if (this.mSquads.active() == null) this.mTurn.interrupt();
        if (bInfiniteTime || !this.mRules.timed()) return;
        this.fTimeLeft = Math.max(0, this.fTimeLeft - dt);
        // Sommando tanti passi puo' restare un'inezia.
        if (this.fTimeLeft > 1e-9) return;
        this.fTimeLeft = 0;
        Log.info(LogCategory.MATCH, "Tempo scaduto");
        this.mTurn.interrupt();
    }

    private void endTurn(World w) {
        int nNow = this.countAlive(), nDead = this.nAlive - nNow;
        this.nAlive = nNow;
        this.fPause = nDead > 0 ? this.mRules.deathPause() : 0;
        this.enter(Phase.FINE_TURNO);
        Log.info(LogCategory.MATCH, "Morti nel turno: " + nDead + ", danni finora: " + this.describeDealt());
        Graves.bury(w, this.mSquads::color);
    }

    /** Finita la pausa si guarda chi ha vinto, altrimenti tocca al prossimo; true se comincia un turno. */
    private boolean afterPause() {
        if (this.fPhaseTime < this.fPause) return false;
        if (this.checkOver()) return false;
        if (!this.bFirst) {
            this.mSquads.next();
        } else {
            // Chi doveva cominciare puo' essere morto nella caduta.
            if (this.mSquads.active() == null) this.mSquads.next();
            if (this.mRules.intro()) {
                this.enter(Phase.PRESENTAZIONE);
                return false;
            }
        }
        this.startTurn();
        return true;
    }

    /** Perde chi non ha piu' vivi; finiti insieme vince chi ha fatto piu' danni, a pari danni nessuno. */
    private boolean checkOver() {
        int nStanding = 0, nLastStanding = -1;
        for (int t = 0; t < this.mSquads.teams(); t++) {
            if (this.mSquads.alive(t).isEmpty()) continue;
            nStanding++;
            nLastStanding = t;
        }
        if (nStanding > 1) return false;
        this.nWinner = nStanding == 1 ? nLastStanding : this.mostDealt();
        this.enter(Phase.FINE_PARTITA);
        Log.info(LogCategory.MATCH, this.nWinner < 0 ? "Pareggio" : "Vince la squadra " + (this.nWinner + 1));
        return true;
    }

    /** Squadra che ha fatto piu' danni; -1 se sono pari. */
    private int mostDealt() {
        int nBest = -1, nMost = -1;
        for (int t = 0; t < this.mSquads.teams(); t++) {
            int n = this.mDealt.applyAsInt(t);
            if (n == nMost) nBest = -1;
            if (n <= nMost) continue;
            nMost = n;
            nBest = t;
        }
        return nBest;
    }

    private String describeDealt() {
        return IntStream.range(0, this.mSquads.teams()).mapToObj(t -> String.valueOf(this.mDealt.applyAsInt(t))).collect(Collectors.joining(" e "));
    }

    private void drawWind() {
        if (!this.mRules.randomWind()) return;
        // Passi interi di 0.1 che stanno nel massimo; il margine perdona 0.3 * 10 = 2.9999.
        int n = (int) Math.floor(this.mRules.windMax() * 10 + 1e-9);
        this.mWind.accept((this.mWindRandom.nextInt(2 * n + 1) - n) / 10.0);
    }

    private void startTurn() {
        this.bFirst = false;
        this.fTimeLeft = this.mRules.turnTime();
        this.mTurn.reset();
        this.enter(Phase.TURNO);
        this.drawWind();
    }

    private void enter(Phase p) {
        this.mPhase = p;
        this.fPhaseTime = 0.0;
        Log.info(LogCategory.MATCH, "Fase " + p);
    }

    private int countAlive() {
        int n = 0;
        for (int t = 0; t < this.mSquads.teams(); t++) n += this.mSquads.alive(t).size();
        return n;
    }

    private static boolean settled(World w) {
        return PhysicsQueries.isSettled(w) && !Tumble.anyRising(w);
    }
}
