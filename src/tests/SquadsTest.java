package tests;

import core.config.CharacterSettings;
import core.config.CharacterSheet;
import core.config.PhysicsSettings;
import core.config.TeamSettings;
import core.log.Log;
import core.log.LogLevel;
import ecs.Entity;
import ecs.World;
import ecs.components.CharacterComponent;
import ecs.components.HealthComponent;
import ecs.components.TransformComponent;
import ecs.systems.PhysicsEvents;
import game.team.SpawnPlanner.Spot;
import game.team.Squads;
import terrain.TerrainMask;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Test headless delle squadre: creazione, turni, personaggi persi. */
public class SquadsTest {

    private static final double DT = TerrainCollisionTest.DT;

    public static void runAllTests() {
        Log.configure(LogLevel.OFF, Map.of(), null);
        testCreation();
        testRotation();
        testFirstTurn();
        testSkipsRemoved();
        testActiveRemoved();
        testShooterRemovedAfterShot();
        testCaptain();
        testNobodyLeft();
        testFewSpots();
        testMembers();
        Log.configure(LogLevel.INFO, Map.of(), null);
        System.out.println("TUTTI I TEST SQUADS PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static TeamSettings team(String mName, int iColor) {
        List<CharacterSheet> l = new ArrayList<>();
        for (int i = 1; i <= 4; i++) l.add(new CharacterSheet(mName + i, mName + i, "", "", "", 0, 0, 1.0, 3, 3, 3, 3, 3, 3));
        return new TeamSettings(mName, iColor, l);
    }

    private static final class Scene {
        final PhysicsEvents ev = new PhysicsEvents();
        final World w = TerrainCollisionTest.world(new TerrainMask(1200, 400), PhysicsSettings.defaults(), this.ev);
        final Squads s;

        Scene(int nSpots) {
            this(nSpots, "");
        }

        /** @param mFirst scheda di chi comincia (vuota = squadra 1) */
        Scene(int nSpots, String mFirst) {
            List<Spot> l = new ArrayList<>();
            for (int i = 0; i < nSpots; i++) l.add(new Spot(i % 2, 100 + 100 * i, 100));
            this.s = new Squads(this.w, List.of(team("A", 0xFF0000FF), team("B", 0xFF00FF00)), l,
                    CharacterSettings.defaults().withFirstTurn(mFirst));
        }

        String name() {
            Entity e = this.s.active();
            return e == null ? "-" : this.w.getComponent(e, CharacterComponent.class).mSheet.name();
        }

        /** Nomi dei prossimi n di turno, dopo quello attuale. */
        String turns(int n) {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < n; i++) {
                this.s.next();
                b.append(this.name()).append(' ');
            }
            return b.toString().trim();
        }

        /** Lo porta sotto la mappa: lo toglie la fisica, come in partita. */
        void drop(Entity e) {
            this.w.getComponent(e, TransformComponent.class).vPosition.set(500, 1000);
            this.w.update(DT);
            LogTest.assertTrue(!this.w.isAlive(e), "tolto dalla fisica");
            this.s.onRemoved(this.ev.all());
            if (this.s.activeLost()) this.s.next();
        }
    }

    private static void testCreation() {
        Scene c = new Scene(8);
        LogTest.assertEquals(4, c.s.alive(0).size(), "prima squadra");
        LogTest.assertEquals(4, c.s.alive(1).size(), "seconda squadra");
        Entity e = c.s.alive(1).get(2);
        LogTest.assertEquals("B3", c.w.getComponent(e, CharacterComponent.class).mSheet.name(), "scheda");
        LogTest.assertEquals(1, c.w.getComponent(e, CharacterComponent.class).nTeam, "squadra");
        LogTest.assertTrue(c.w.getComponent(e, TransformComponent.class).vPosition.getX() == 600, "terzo posto della squadra");
    }

    private static void testRotation() {
        Scene c = new Scene(8);
        LogTest.assertEquals("A1", c.name(), "primo");
        LogTest.assertEquals("B1 A2 B2 A3 B3 A4 B4 A1", c.turns(8), "giro completo");
    }

    private static void testFirstTurn() {
        Scene c = new Scene(8, "B3");
        LogTest.assertEquals("B3", c.name(), "comincia chi e' indicato");
        LogTest.assertEquals("A1 B4 A2 B1", c.turns(4), "poi si alterna, la sua squadra riprende dopo di lui");
        LogTest.assertEquals("A1", new Scene(8, "Z9").name(), "scheda assente: comincia la squadra 1");
    }

    private static void testSkipsRemoved() {
        Scene c = new Scene(8);
        c.drop(c.s.alive(0).get(1));
        LogTest.assertEquals("A1", c.name(), "il turno non cambia");
        LogTest.assertEquals("B1 A3 B2 A4 B3 A1 B4 A3", c.turns(8), "salta A2");
        for (Entity e : c.s.alive(1)) c.drop(e);
        LogTest.assertEquals("A4 A1 A3", c.turns(3), "resta una squadra sola");
    }

    private static void testActiveRemoved() {
        Scene c = new Scene(8);
        c.drop(c.s.active());
        LogTest.assertEquals("B1", c.name(), "tocca al successivo");
        LogTest.assertEquals(3, c.s.alive(0).size(), "uno in meno");
    }

    /** Chi ha sparato cade fuori mentre il colpo vola: il turno passa una volta sola, quando lo decide TurnFlow. */
    private static void testShooterRemovedAfterShot() {
        Scene c = new Scene(8);
        c.w.getComponent(c.s.active(), TransformComponent.class).vPosition.set(500, 1000);
        c.w.update(DT);
        c.s.onRemoved(c.ev.all());
        LogTest.assertTrue(c.s.active() == null, "nessuno di turno finche' il mondo non e' fermo");
        c.s.next();
        LogTest.assertEquals("B1", c.name(), "tocca al primo dell'altra squadra, non al secondo");
    }

    private static void testCaptain() {
        Scene c = new Scene(8);
        LogTest.assertEquals(0, c.s.activeTeam(), "squadra di turno");
        LogTest.assertTrue(!c.s.activeIsCaptain(), "squadra senza capitano");
        TeamSettings a = team("A", 0xFF0000FF);
        List<Spot> l = List.of(new Spot(0, 100, 100), new Spot(0, 200, 100));
        Squads s = new Squads(c.w, List.of(new TeamSettings("A", 0xFF0000FF, a.members(), "A2", "")), l, CharacterSettings.defaults());
        LogTest.assertTrue(!s.activeIsCaptain(), "A1 non e' il capitano");
        s.next();
        LogTest.assertTrue(s.activeIsCaptain(), "A2 e' il capitano");
    }

    private static void testNobodyLeft() {
        Scene c = new Scene(8);
        for (int i = 0; i < 8; i++) c.drop(c.s.active());
        LogTest.assertTrue(c.s.active() == null, "nessuno");
        c.s.next();
        LogTest.assertTrue(c.s.active() == null, "ancora nessuno");
        LogTest.assertEquals("nessuno", c.s.describeActive(), "overlay");
    }

    private static String rows(Squads s, int nTeam) {
        StringBuilder b = new StringBuilder();
        for (Squads.Member m : s.members(nTeam)) b.append(m.sheet().name()).append(' ').append(m.hp()).append('/').append(m.max()).append(m.active() ? "* " : " ");
        return b.toString().trim();
    }

    /** Una riga per ogni personaggio in campo; chi non esiste piu' resta, a 0. */
    private static void testMembers() {
        Scene c = new Scene(8);
        LogTest.assertEquals("A1 100/100* A2 100/100 A3 100/100 A4 100/100", rows(c.s, 0), "squadra di turno");
        LogTest.assertEquals("B1 100/100 B2 100/100 B3 100/100 B4 100/100", rows(c.s, 1), "l'altra squadra");
        c.w.getComponent(c.s.alive(0).get(2), HealthComponent.class).nHp = 40;
        c.drop(c.s.alive(0).get(1));
        c.s.next();
        LogTest.assertEquals("A1 100/100 A2 0/100 A3 40/100 A4 100/100", rows(c.s, 0), "un ferito e uno caduto fuori mappa");
        LogTest.assertEquals("B1 100/100* B2 100/100 B3 100/100 B4 100/100", rows(c.s, 1), "turno passato");
        Scene mFew = new Scene(3);
        LogTest.assertEquals("2 1", mFew.s.members(0).size() + " " + mFew.s.members(1).size(), "tre posti");
        Scene mNone = new Scene(0);
        LogTest.assertTrue(mNone.s.members(0).isEmpty() && mNone.s.members(1).isEmpty(), "nessun posto");
    }

    private static void testFewSpots() {
        Scene c = new Scene(3);
        LogTest.assertEquals(2, c.s.alive(0).size(), "due posti");
        LogTest.assertEquals(1, c.s.alive(1).size(), "un posto");
        LogTest.assertEquals("-", new Scene(0).name(), "nessun posto, nessun errore");
    }
}
