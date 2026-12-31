package tests;

import core.log.Log;
import core.log.LogLevel;
import core.config.CharacterSettings;
import core.config.CharacterSheet;
import core.config.TeamSettings;
import ecs.World;
import ecs.components.CharacterComponent;
import ecs.components.SleepComponent;
import game.team.SpawnPlanner;
import game.team.Squads;
import game.team.TurnFlow;
import game.team.TurnFlow.Phase;

import java.util.List;
import java.util.Map;

/** Test headless del passaggio del turno: dopo lo sparo, a mondo fermo, una volta sola. */
public class TurnFlowTest {

    private static final double DT = 0.01;

    public static void runAllTests() {
        Log.configure(LogLevel.OFF, Map.of(), null);
        testNoShotNeverPasses();
        testPassesOnceWhenSettled();
        testWaitsForProjectile();
        testTimeout();
        testTimeoutStartsAfterProjectile();
        testOrphanProjectile();
        testSecondShotWindow();
        testWindowExpires();
        testWindowLeft();
        testInterrupt();
        testReset();
        testMinimumWait();
        testShortTimeoutWaitsForPlane();
        testWaitsForRising();
        testHold();
        testInfiniteWindow();
        Log.configure(LogLevel.INFO, Map.of(), null);
        System.out.println("TUTTI I TEST TURNFLOW PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    /** Secondi fino al passaggio del turno; -1 se non passa entro fMax. */
    private static double passesAfter(TurnFlow t, double fMax, boolean bSettled, boolean bAlive) {
        for (int i = 1; i <= Math.round(fMax / DT); i++) if (t.update(DT, bSettled, bAlive, false)) return i * DT;
        return -1;
    }

    private static void testNoShotNeverPasses() {
        TurnFlow t = new TurnFlow(8);
        LogTest.assertTrue(passesAfter(t, 60, true, false) < 0, "senza sparo il turno resta");
        LogTest.assertTrue(t.canAct(), "si puo' agire");
    }

    private static void testPassesOnceWhenSettled() {
        TurnFlow t = new TurnFlow(8);
        t.onFired(false, 0);
        LogTest.assertEquals(Phase.WAITING, t.phase(), "dopo lo sparo");
        LogTest.assertTrue(!t.canAct(), "fermo dopo lo sparo");
        LogTest.assertTrue(passesAfter(t, 0.5, true, false) > 0, "mondo fermo: passa quasi subito");
        LogTest.assertEquals(Phase.AIMING, t.phase(), "nuovo turno");
        LogTest.assertTrue(passesAfter(t, 20, true, false) < 0, "una volta sola");
    }

    private static void testWaitsForProjectile() {
        TurnFlow t = new TurnFlow(8);
        t.onFired(false, 0);
        LogTest.assertTrue(passesAfter(t, 5, true, true) < 0, "proiettile in volo: aspetta");
        LogTest.assertTrue(t.update(DT, true, false, false), "esploso e fermo: passa");
    }

    private static void testTimeout() {
        TurnFlow t = new TurnFlow(8);
        t.onFired(false, 0);
        TerrainCollisionTest.near(8, passesAfter(t, 20, false, false), 2 * DT, "mondo mai fermo");
        LogTest.assertTrue(passesAfter(t, 20, false, false) < 0, "una volta sola");
    }

    private static void testTimeoutStartsAfterProjectile() {
        TurnFlow t = new TurnFlow(8);
        t.onFired(false, 0);
        LogTest.assertTrue(passesAfter(t, 10, false, true) < 0, "aereo in volo oltre gli 8 s: aspetta");
        TerrainCollisionTest.near(8, passesAfter(t, 20, false, false), 2 * DT, "poi 8 s per fermarsi");
    }

    private static void testOrphanProjectile() {
        TurnFlow t = new TurnFlow(8);
        t.onFired(false, 0);
        double f = passesAfter(t, 100, true, true);
        LogTest.assertTrue(f > 8 && f < 60, "un proiettile eterno non blocca la partita: " + f);
    }

    private static void testSecondShotWindow() {
        TurnFlow t = new TurnFlow(8);
        t.onFired(true, 5);
        LogTest.assertEquals(Phase.FIRED, t.phase(), "finestra aperta");
        LogTest.assertTrue(passesAfter(t, 3, true, false) < 0, "non passa a finestra aperta");
        LogTest.assertTrue(t.canAct(), "si puo' sparare ancora");
        t.onFired(false, 5);
        LogTest.assertTrue(!t.canAct(), "secondo colpo: finestra chiusa");
        LogTest.assertTrue(passesAfter(t, 0.5, true, false) > 0, "passa");
    }

    private static void testWindowExpires() {
        TurnFlow t = new TurnFlow(8);
        t.onFired(true, 5);
        TerrainCollisionTest.near(5, passesAfter(t, 20, true, false), 3 * DT, "finestra scaduta: passa");
    }

    /** Secondi mostrati dall'orologio dopo il primo colpo. */
    private static void testWindowLeft() {
        TurnFlow t = new TurnFlow(8);
        LogTest.assertTrue(Double.isNaN(t.windowLeft()), "prima dello sparo");
        t.onFired(true, 5);
        LogTest.assertEquals(5.0, t.windowLeft(), "finestra appena aperta");
        passesAfter(t, 2, true, false);
        TerrainCollisionTest.near(3, t.windowLeft(), 1e-6, "dopo 2 s");
        t.onFired(false, 5);
        LogTest.assertTrue(Double.isNaN(t.windowLeft()), "in attesa");
    }

    private static void testInterrupt() {
        for (boolean bFired : new boolean[] {false, true}) {
            TurnFlow t = new TurnFlow(8);
            if (bFired) t.onFired(true, 5);
            t.interrupt();
            LogTest.assertTrue(!t.canAct(), "non si agisce piu'");
            LogTest.assertTrue(passesAfter(t, 2, false, false) < 0, "aspetta che tutto sia fermo");
            LogTest.assertTrue(passesAfter(t, 0.5, true, false) > 0, "chi giocava non c'e' piu': passa al fermo");
        }
    }

    /** Anche a mondo gia' fermo resta il tempo di vedere la fiammata (0.12 s). */
    private static void testMinimumWait() {
        TurnFlow t = new TurnFlow(8);
        t.onFired(false, 0);
        double f = passesAfter(t, 2, true, false);
        LogTest.assertTrue(f > 0.12 && f < 0.5, "breve attesa dopo lo sparo: " + f);
    }

    /** Un aereo impiega circa 7 s ad attraversare la mappa: un'attesa massima corta non deve tagliarlo. */
    private static void testShortTimeoutWaitsForPlane() {
        TurnFlow t = new TurnFlow(1);
        t.onFired(false, 0);
        LogTest.assertTrue(passesAfter(t, 8, true, true) < 0, "aereo in volo con turn.settleTimeout=1");
    }

    /** Ferma tutto finche' non comincia un turno: niente azioni e niente passaggi, nemmeno se chi gioca muore. */
    private static void testHold() {
        TurnFlow t = new TurnFlow(8);
        t.hold();
        LogTest.assertTrue(!t.canAct(), "nessuno agisce");
        t.interrupt();
        LogTest.assertTrue(passesAfter(t, 20, true, false) < 0, "non passa");
        LogTest.assertTrue(Double.isNaN(t.windowLeft()), "nessuna finestra");
        t.reset();
        LogTest.assertTrue(t.canAct(), "turno nuovo");
    }

    private static void testInfiniteWindow() {
        TurnFlow t = new TurnFlow(8);
        t.onFired(true, 5);
        for (int i = 0; i < 2000; i++) t.update(DT, true, false, true);
        LogTest.assertEquals(5.0, t.windowLeft(), "col tempo infinito la finestra resta aperta");
    }

    private static void testReset() {
        TurnFlow t = new TurnFlow(8);
        t.onFired(false, 0);
        t.reset();
        LogTest.assertTrue(t.canAct(), "nuovo turno");
        LogTest.assertTrue(passesAfter(t, 10, true, false) < 0, "lo sparo di prima non conta");
    }

    /** A mondo fermo il turno aspetta chi si sta ancora rialzando, ma non oltre l'attesa massima. */
    private static void testWaitsForRising() {
        for (boolean bForever : new boolean[] {false, true}) {
            World w = new World();
            TeamSettings a = new TeamSettings("A", 0xFF0000FF, List.of(new CharacterSheet("a", "A", "", "", "", 0, 0, 1, 3, 3, 3, 3, 3, 3)));
            Squads s = new Squads(w, List.of(a), List.of(new SpawnPlanner.Spot(0, 100, 100)), CharacterSettings.defaults());
            CharacterComponent c = w.getComponent(s.active(), CharacterComponent.class);
            w.getComponent(s.active(), SleepComponent.class).bAsleep = true;
            TurnFlow t = new TurnFlow(8);
            t.onFired(false, 0);
            c.bRising = true;
            double fWait = bForever ? 7.9 : 2;
            for (int i = 0; i < Math.round(fWait / DT); i++) LogTest.assertTrue(!t.advance(w, s, List.of(), false, false, DT), "aspetta chi si rialza");
            c.bRising = bForever;
            boolean bPassed = false;
            for (int i = 0; i < (bForever ? 20 : 1); i++) bPassed |= t.advance(w, s, List.of(), false, false, DT);
            LogTest.assertTrue(bPassed, bForever ? "attesa massima" : "in piedi: tocca al prossimo");
        }
    }
}
