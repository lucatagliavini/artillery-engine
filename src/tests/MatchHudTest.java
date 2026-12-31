package tests;

import core.config.CharacterSettings;
import core.config.CharacterSheet;
import core.config.PhysicsSettings;
import core.config.TeamSettings;
import core.config.WeaponRules;
import core.log.Log;
import core.log.LogLevel;
import ecs.Entity;
import ecs.World;
import ecs.components.HealthComponent;
import ecs.systems.PhysicsEvents;
import game.team.SpawnPlanner.Spot;
import game.team.Squads;
import graphics.hud.MatchHud;
import graphics.hud.MatchHud.Box;
import graphics.hud.WeaponHud;
import terrain.TerrainMask;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Test headless di colonne delle squadre e orologio: testi, barre che scendono, posizioni. */
public class MatchHudTest {

    public static void runAllTests() {
        Log.configure(LogLevel.OFF, Map.of(), null);
        testClock();
        testCheats();
        testBarsDrop();
        testRemovedDrops();
        testHealthText();
        testWindowClock();
        testLayout();
        testUnevenTeams();
        Log.configure(LogLevel.INFO, Map.of(), null);
        System.out.println("TUTTI I TEST MATCHHUD PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    /** @param nHealth caratteristica della vita dei componenti, uno per personaggio */
    private static TeamSettings team(String mName, int... nHealth) {
        List<CharacterSheet> l = new ArrayList<>();
        for (int i = 0; i < nHealth.length; i++) l.add(new CharacterSheet(mName + i, mName + i, "", "", "", 0, 0, 1.0, nHealth[i], 3, 3, 3, 3, 3));
        return new TeamSettings(mName, 0xFF0000FF, l);
    }

    private static final class Scene {
        final World w = TerrainCollisionTest.world(new TerrainMask(1200, 400), PhysicsSettings.defaults(), new PhysicsEvents());
        final List<TeamSettings> teams;
        final Squads s;

        Scene(TeamSettings... t) {
            this.teams = List.of(t);
            List<Spot> l = new ArrayList<>();
            for (int i = 0; i < t.length; i++) for (int k = 0; k < t[i].members().size(); k++) l.add(new Spot(i, 100 + 100 * l.size(), 100));
            this.s = new Squads(this.w, this.teams, l, CharacterSettings.defaults());
        }

        MatchHud hud() {
            return new MatchHud(this.s, this.teams, null);
        }
    }

    private static void step(MatchHud h, double fSeconds) {
        for (int i = 0; i < Math.round(fSeconds / 0.01); i++) h.step(0.01);
    }

    private static void testClock() {
        LogTest.assertEquals("00:30", MatchHud.clock(30, false), "inizio");
        LogTest.assertEquals("00:30", MatchHud.clock(29.1, false), "arrotonda in su");
        LogTest.assertEquals("00:05", MatchHud.clock(5, false), "cinque");
        LogTest.assertEquals("00:00", MatchHud.clock(0, false), "scaduto");
        LogTest.assertEquals("00:00", MatchHud.clock(-1, false), "mai negativo");
        LogTest.assertEquals("01:15", MatchHud.clock(75, false), "oltre il minuto");
        LogTest.assertEquals("--:--", MatchHud.clock(12, true), "tempo infinito");
        LogTest.assertTrue(MatchHud.low(5) && !MatchHud.low(5.1), "ultimi 5 secondi");
    }

    private static void testCheats() {
        WeaponRules r = WeaponRules.defaults();
        LogTest.assertEquals("", MatchHud.cheats(r), "nessun trucco");
        LogTest.assertEquals("TRUCCHI: munizioni ∞", MatchHud.cheats(r.withCheats(true, false)), "munizioni");
        LogTest.assertEquals("TRUCCHI: munizioni ∞, tempo ∞", MatchHud.cheats(r.withCheats(true, true)), "tutti e due");
    }

    private static void testBarsDrop() {
        Scene c = new Scene(team("A", 3, 3), team("B", 3));
        MatchHud h = c.hud();
        LogTest.assertEquals(100.0, h.shown(0, 1), "piena all'inizio");
        c.w.getComponent(c.s.alive(0).get(1), HealthComponent.class).nHp = 50;
        step(h, 0.25);
        TerrainCollisionTest.near(75, h.shown(0, 1), 1e-6, "scende di una vita massima al secondo");
        step(h, 0.75);
        TerrainCollisionTest.near(50, h.shown(0, 1), 1e-6, "arrivata");
        step(h, 1);
        TerrainCollisionTest.near(50, h.shown(0, 1), 1e-6, "e li' resta");
        LogTest.assertEquals(100.0, h.shown(0, 0), "gli altri no");
        LogTest.assertEquals(100.0, new Scene(team("A", 3)).hud().shown(0, 0), "mappa nuova: piena");
    }

    /** Il corpo sparisce (affondato, fuori mappa): la barra scende a 0 senza errori. */
    private static void testRemovedDrops() {
        Scene c = new Scene(team("A", 3, 3), team("B", 3));
        MatchHud h = c.hud();
        Entity e = c.s.alive(0).get(1);
        c.w.destroyEntity(e);
        step(h, 1.1);
        LogTest.assertEquals(0.0, h.shown(0, 1), "a zero");
    }

    private static void testHealthText() {
        LogTest.assertEquals("115 / 115", MatchHud.health(115, 115), "piena");
        LogTest.assertEquals("78 / 115", MatchHud.health(77.2, 115), "mentre scende arrotonda in su: 0 solo da morto");
        LogTest.assertEquals("0 / 85", MatchHud.health(0, 85), "morto");
    }

    /** Il secondo timer c'e' solo mentre si aspetta il colpo successivo; i trucchi gli lasciano il posto. */
    private static void testWindowClock() {
        LogTest.assertTrue(!MatchHud.hasWindow(Double.NaN), "nessun colpo da aspettare");
        LogTest.assertTrue(MatchHud.hasWindow(5) && MatchHud.hasWindow(0), "secondo colpo");
        Box k = MatchHud.clockBox(), b = MatchHud.windowBox();
        LogTest.assertEquals(k.x() + k.w() / 2, b.x() + b.w() / 2, "centrato sotto l'orologio");
        LogTest.assertTrue(b.w() < k.w() && b.h() < k.h(), "piu' piccolo");
        LogTest.assertTrue(b.y() >= k.y() + k.h(), "sotto");
        LogTest.assertTrue(MatchHud.cheatsBox(true).y() >= b.y() + b.h(), "trucchi sotto il secondo timer");
        LogTest.assertTrue(MatchHud.cheatsBox(false).y() < MatchHud.cheatsBox(true).y(), "senza, salgono");
    }

    private static boolean touch(Box a, Box b) {
        return a.x() < b.x() + b.w() && b.x() < a.x() + a.w() && a.y() < b.y() + b.h() && b.y() < a.y() + a.h();
    }

    private static void testLayout() {
        List<Box> l = new ArrayList<>(List.of(MatchHud.clockBox(), MatchHud.windowBox(), MatchHud.cheatsBox(true), WeaponHud.box(), MatchHud.title(0), MatchHud.title(1)));
        for (int i = 0; i < 4; i++) {
            Box a = MatchHud.row(0, i), b = MatchHud.row(1, i);
            l.add(a);
            l.add(b);
            TerrainCollisionTest.near(1280, a.x() + b.x() + b.w(), 1e-9, "colonne simmetriche");
            Box p = MatchHud.arrow(0, i), q = MatchHud.arrow(1, i);
            l.add(p);
            l.add(q);
            TerrainCollisionTest.near(1280, p.x() + q.x() + q.w(), 1e-9, "frecce simmetriche");
            TerrainCollisionTest.near(a.y() + a.h() / 2, p.y() + p.h() / 2, 1e-9, "freccia a meta' della sua riga");
            LogTest.assertTrue(p.x() >= a.x() + a.w() && q.x() + q.w() <= b.x(), "freccia dal lato interno");
            LogTest.assertEquals(a.y(), b.y(), "stessa altezza");
        }
        for (int i = 0; i < l.size(); i++) {
            Box a = l.get(i);
            LogTest.assertTrue(a.x() >= 0 && a.y() >= 0 && a.x() + a.w() <= 1280 && a.y() + a.h() <= 720, "dentro lo schermo: " + a);
            for (int k = i + 1; k < l.size(); k++) LogTest.assertTrue(!touch(a, l.get(k)), a + " tocca " + l.get(k));
        }
    }

    private static void testUnevenTeams() {
        Scene c = new Scene(team("A", 3, 3, 3, 3), team("B", 3));
        MatchHud h = c.hud();
        step(h, 0.1);
        LogTest.assertEquals(100.0, h.shown(1, 0), "l'unico della seconda squadra");
        step(new Scene(team("A"), team("B")).hud(), 0.1);
    }
}
