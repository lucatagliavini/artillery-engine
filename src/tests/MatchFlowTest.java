package tests;

import core.log.Log;
import core.log.LogLevel;
import ecs.Entity;
import ecs.components.CharacterComponent.State;
import ecs.components.CircleColliderComponent;
import ecs.components.VelocityComponent;
import game.character.CharacterCommand;
import game.match.MatchFlow;
import game.match.MatchFlow.Phase;
import game.match.MatchRules;
import game.weapon.WeaponCategory;
import game.weapon.WeaponCommand;
import game.weapon.WeaponDef;
import game.weapon.WeaponParams;
import game.weapon.WeaponSystem;
import tests.WeaponSystemTest.Scene;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Test headless delle fasi della partita, coi sistemi veri: caduta, tempo del turno, fine del turno. */
public class MatchFlowTest {

    private static final double DT = WeaponSystemTest.DT;
    private static final int H = WeaponSystemTest.H;
    private static final WeaponDef RIFLE = WeaponSystemTest.RIFLE;
    private static final WeaponDef GRENADE = WeaponSystemTest.weapon("granata", WeaponCategory.ESPLOSIVO, -1, 40, 2800,
            new WeaponParams.Thrown(900, 1.2, false));
    private static final MatchRules RULES = new MatchRules(30, 1.5, 1, false, true, true);

    public static void runAllTests() {
        Log.configure(LogLevel.OFF, Map.of(), null);
        try {
            testFallThenTurn();
            testFallTimeout();
            testIntroWaits();
            testTimeExpires();
            testClockStopsAtShot();
            testExpiresInJump();
            testExpiresWhileCharging();
            testInfiniteTime();
            testUntimed();
            testDeathPause();
            testNoDeathNoPause();
            testActiveRemovedBeforeShot();
            testDeadInTheFall();
            testSkipTurn();
        } finally {
            Log.configure(LogLevel.INFO, Map.of(), null);
        }
        System.out.println("TUTTI I TEST MATCHFLOW PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    /** Scena di WeaponSystemTest guidata da MatchFlow. */
    static final class Match {
        final Scene c;
        final MatchFlow flow;
        final List<Double> winds = new ArrayList<>();
        final int[] dealt = new int[2];
        boolean bInfinite = false;
        /** Turni cominciati. */
        int nTurns = 0;

        Match(MatchRules r, WeaponDef... mWeapons) {
            this(r, 7, mWeapons);
        }

        Match(MatchRules r, long nSeed, WeaponDef... mWeapons) {
            this.c = new Scene(mWeapons);
            this.flow = new MatchFlow(this.c.s, this.c.turn, r, 8, nSeed, this.winds::add, t -> this.dealt[t]);
        }

        void step(WeaponCommand cmd) {
            this.c.mWeapon = cmd;
            this.c.w.update(DT);
            if (this.flow.step(this.c.w, this.c.ev.all(), WeaponSystem.projectilesAlive(this.c.w) > 0, this.bInfinite, DT)) this.nTurns++;
        }

        void run(double fSeconds) {
            for (int i = 0; i < Math.round(fSeconds / DT); i++) this.step(WeaponCommand.NONE);
        }

        /** Secondi fino a questa fase; fallisce oltre fMax. */
        double until(Phase p, double fMax) {
            for (int i = 0; i * DT < fMax; i++) {
                if (this.flow.phase() == p) return i * DT;
                this.step(WeaponCommand.NONE);
            }
            throw new AssertionError("fase " + p + " non raggiunta in " + fMax + " s, ancora in " + this.flow.phase());
        }

        void kill(Entity e) {
            this.c.damage.hurt(this.c.w, e, 10000, null, -1);
        }
    }

    static Match playing(WeaponDef... mWeapons) {
        Match m = new Match(RULES, mWeapons);
        m.until(Phase.TURNO, 1);
        return m;
    }

    /** Corpo che non si ferma mai: nessun sistema lo muove, ma conta come sveglio. */
    private static Entity restless(Scene c) {
        Entity e = c.w.createEntity();
        c.w.addComponent(e, new VelocityComponent(0, 0));
        c.w.addComponent(e, new CircleColliderComponent(1));
        return e;
    }

    private static void testFallThenTurn() {
        Match m = new Match(RULES, RIFLE);
        Entity e = restless(m.c);
        LogTest.assertEquals(Phase.CADUTA, m.flow.phase(), "si comincia cadendo");
        LogTest.assertTrue(!m.c.turn.canAct(), "in caduta nessuno agisce");
        m.c.mMove = new CharacterCommand(1, true, false, 900, 0);
        m.step(WeaponSystemTest.FIRE);
        m.run(2);
        LogTest.assertEquals(Phase.CADUTA, m.flow.phase(), "qualcosa si muove ancora");
        TerrainCollisionTest.near(300, m.c.pos(m.c.s.active()).getX(), 0.01, "non cammina");
        LogTest.assertTrue(m.c.weapons.shotAge() > 100, "non spara");
        m.c.mMove = CharacterCommand.NONE;
        m.c.w.destroyEntity(e);
        m.step(WeaponCommand.NONE);
        LogTest.assertEquals(Phase.TURNO, m.flow.phase(), "tutto fermo: primo turno");
        LogTest.assertTrue(m.c.turn.canAct(), "ora si agisce");
        LogTest.assertEquals("A1", m.c.name(), "comincia il primo");
        LogTest.assertEquals(30.0, m.flow.timeLeft(), "tempo pieno");
        LogTest.assertEquals(1, m.nTurns, "inizio del turno segnalato");
    }

    private static void testFallTimeout() {
        Match m = new Match(RULES, RIFLE);
        restless(m.c);
        TerrainCollisionTest.near(8, m.until(Phase.TURNO, 20), 3 * DT, "mondo mai fermo");
    }

    private static void testIntroWaits() {
        Match m = new Match(MatchRules.defaults(), RIFLE);
        m.until(Phase.PRESENTAZIONE, 1);
        m.run(5);
        LogTest.assertEquals(Phase.PRESENTAZIONE, m.flow.phase(), "dura finche' non lo dice chi la mostra");
        LogTest.assertTrue(!m.c.turn.canAct(), "nessuno agisce");
        m.flow.introDone();
        LogTest.assertEquals(Phase.TURNO, m.flow.phase(), "primo turno");
        LogTest.assertEquals(30.0, m.flow.timeLeft(), "il tempo parte adesso");
        m.run(1);
        m.flow.introDone();
        TerrainCollisionTest.near(29, m.flow.timeLeft(), 1e-6, "fuori dalla presentazione non fa nulla");
    }

    private static void testTimeExpires() {
        Match m = playing(RIFLE);
        TerrainCollisionTest.near(30, m.until(Phase.ASSESTAMENTO, 40), 2 * DT, "tempo scaduto");
        LogTest.assertEquals("A1", m.c.name(), "il turno passa dopo l'assestamento");
        LogTest.assertTrue(!m.c.turn.canAct(), "ma non agisce piu'");
        m.until(Phase.TURNO, 1);
        LogTest.assertEquals("B1", m.c.name(), "tocca all'altra squadra");
        LogTest.assertEquals(2, m.nTurns, "una volta sola");
        LogTest.assertEquals(30.0, m.flow.timeLeft(), "di nuovo tempo pieno");
        m.run(5);
        LogTest.assertEquals("B1", m.c.name(), "e resta a lui");
    }

    private static void testClockStopsAtShot() {
        Match m = playing(RIFLE);
        m.c.aim(300, 0);
        m.run(10);
        m.step(WeaponSystemTest.FIRE);
        double f = m.flow.timeLeft();
        TerrainCollisionTest.near(20, f, 3 * DT, "dieci secondi usati");
        m.run(3);
        LogTest.assertEquals(f, m.flow.timeLeft(), "fermo dal primo sparo");
        LogTest.assertEquals(Phase.TURNO, m.flow.phase(), "resta il secondo colpo");
        m.until(Phase.ASSESTAMENTO, 3);
        m.until(Phase.TURNO, 5);
        LogTest.assertEquals("B1", m.c.name(), "passa");
    }

    private static void testExpiresInJump() {
        Match m = playing(RIFLE);
        Entity a1 = m.c.s.active();
        m.run(29.6);
        m.c.mMove = new CharacterCommand(0, true, false, 900, 0);
        m.step(WeaponCommand.NONE);
        m.c.mMove = CharacterCommand.NONE;
        m.until(Phase.ASSESTAMENTO, 1);
        LogTest.assertEquals(State.AIRBORNE, m.c.ch(a1).state, "scaduto in volo");
        while (m.flow.phase() == Phase.ASSESTAMENTO) {
            LogTest.assertEquals("A1", m.c.name(), "ancora suo");
            m.step(WeaponCommand.NONE);
        }
        LogTest.assertEquals(State.GROUNDED, m.c.ch(a1).state, "passa solo dopo l'atterraggio");
    }

    private static void testExpiresWhileCharging() {
        Match m = playing(GRENADE);
        m.run(29.5);
        m.step(WeaponSystemTest.FIRE);
        while (m.flow.phase() == Phase.TURNO) m.step(WeaponSystemTest.HELD);
        LogTest.assertEquals(Phase.ASSESTAMENTO, m.flow.phase(), "tempo scaduto durante la carica");
        m.step(WeaponSystemTest.HELD);
        LogTest.assertEquals(0.0, m.c.weapons.charge(), "barra vuota");
        m.step(WeaponCommand.NONE);
        LogTest.assertEquals(0L, WeaponSystem.projectilesAlive(m.c.w), "al rilascio nessun colpo");
        m.until(Phase.TURNO, 1);
        LogTest.assertEquals("B1", m.c.name(), "passa");
        for (int i = 0; i < 60; i++) m.step(WeaponSystemTest.HELD);
        LogTest.assertEquals(0.0, m.c.weapons.charge(), "il tasto tenuto non carica al successivo");
    }

    private static void testInfiniteTime() {
        Match m = playing(RIFLE);
        m.bInfinite = true;
        m.run(60);
        LogTest.assertEquals(Phase.TURNO, m.flow.phase(), "tempo infinito");
        LogTest.assertEquals(30.0, m.flow.timeLeft(), "non scorre");
        m.c.aim(300, 0);
        m.step(WeaponSystemTest.FIRE);
        m.run(20);
        LogTest.assertEquals(Phase.TURNO, m.flow.phase(), "aperta anche la finestra del secondo colpo");
        m.bInfinite = false;
        m.until(Phase.ASSESTAMENTO, 6);
    }

    /** Con uno script di prova il turno non scade, ma la finestra del secondo colpo si'. */
    private static void testUntimed() {
        Match m = new Match(MatchRules.defaults().forScript(), RIFLE);
        m.until(Phase.TURNO, 1);
        m.run(60);
        LogTest.assertEquals(Phase.TURNO, m.flow.phase(), "non scade");
        m.c.aim(300, 0);
        m.step(WeaponSystemTest.FIRE);
        m.until(Phase.ASSESTAMENTO, 6);
    }

    private static void testDeathPause() {
        Match m = playing(RIFLE);
        Entity b1 = m.c.s.alive(1).get(0);
        m.kill(b1);
        m.run(1);
        m.c.aim(300, 0);
        m.step(WeaponSystemTest.FIRE);
        m.step(WeaponSystemTest.FIRE);
        m.until(Phase.FINE_TURNO, 8);
        LogTest.assertTrue(!m.c.w.isAlive(b1), "al suo posto c'e' la lapide");
        LogTest.assertTrue(!m.c.turn.canAct(), "nella pausa nessuno agisce");
        m.c.mMove = new CharacterCommand(1, true, false, 900, 0);
        TerrainCollisionTest.near(1.5, m.until(Phase.TURNO, 5), 3 * DT, "pausa per vederlo");
        LogTest.assertEquals("B2", m.c.name(), "poi il prossimo, saltando il morto");
    }

    private static void testNoDeathNoPause() {
        Match m = playing(RIFLE);
        m.c.aim(300, 0);
        m.step(WeaponSystemTest.FIRE);
        m.step(WeaponSystemTest.FIRE);
        LogTest.assertEquals(Phase.ASSESTAMENTO, m.flow.phase(), "secondo colpo sparato");
        LogTest.assertTrue(m.until(Phase.TURNO, 5) < 0.5, "nessun morto, nessuna pausa");
    }

    private static void testActiveRemovedBeforeShot() {
        Match m = playing(RIFLE);
        m.c.pos(m.c.s.active()).set(300, H + 100);
        m.until(Phase.ASSESTAMENTO, 1);
        m.until(Phase.FINE_TURNO, 2);
        m.until(Phase.TURNO, 3);
        LogTest.assertEquals("B1", m.c.name(), "tocca al successivo");
        LogTest.assertEquals(2, m.nTurns, "una volta sola");
        m.run(5);
        LogTest.assertEquals("B1", m.c.name(), "e resta a lui");
    }

    /** Chi doveva cominciare muore nella caduta: comincia il successivo. */
    private static void testDeadInTheFall() {
        Match m = new Match(RULES, RIFLE);
        m.c.pos(m.c.s.active()).set(300, H + 100);
        m.until(Phase.FINE_TURNO, 1);
        TerrainCollisionTest.near(1.5, m.until(Phase.TURNO, 5), 3 * DT, "pausa per vederlo");
        LogTest.assertEquals("B1", m.c.name(), "comincia il successivo");
        LogTest.assertEquals(1, m.nTurns, "un turno solo cominciato");
    }

    /** Tab: turno nuovo subito, ma solo mentre si gioca. */
    private static void testSkipTurn() {
        Match m = new Match(RULES, RIFLE);
        LogTest.assertTrue(!m.flow.skipTurn(), "in caduta no");
        m.until(Phase.TURNO, 1);
        m.run(3);
        LogTest.assertTrue(m.flow.skipTurn(), "nel turno si'");
        LogTest.assertEquals("B1", m.c.name(), "successivo");
        LogTest.assertEquals(30.0, m.flow.timeLeft(), "tempo pieno");
        m.c.aim(300, 0);
        m.step(WeaponSystemTest.FIRE);
        LogTest.assertTrue(m.flow.skipTurn(), "anche nella finestra del secondo colpo");
        LogTest.assertEquals("A2", m.c.name(), "successivo");
        m.step(WeaponSystemTest.FIRE);
        m.step(WeaponSystemTest.FIRE);
        LogTest.assertTrue(!m.flow.skipTurn(), "nell'assestamento no");
        m.kill(m.c.s.alive(1).get(0));
        m.until(Phase.FINE_TURNO, 8);
        LogTest.assertTrue(!m.flow.skipTurn(), "a fine turno no");
    }
}
