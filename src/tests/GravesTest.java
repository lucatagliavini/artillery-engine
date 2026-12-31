package tests;

import core.config.PhysicsSettings;
import core.config.WaterSettings;
import core.log.Log;
import core.log.LogLevel;
import ecs.Entity;
import ecs.components.CharacterComponent.State;
import ecs.components.HealthComponent;
import ecs.components.ShapeRenderComponent;
import ecs.components.SleepComponent;
import ecs.components.TransformComponent;
import ecs.systems.PhysicsEvents.Hurt;
import ecs.systems.WaterSystem;
import effects.ParticleSystem;
import game.character.Tumble;
import game.damage.Blow;
import game.damage.Graves;
import game.team.TurnFlow.Phase;
import game.weapon.WeaponCategory;
import game.weapon.WeaponCommand;
import game.weapon.WeaponDef;
import game.weapon.WeaponParams;
import math.Vector2D;
import terrain.TerrainMask;
import tests.WeaponSystemTest.Scene;
import water.WaterSurface;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Morte, lapidi e turni, coi sistemi veri. */
public class GravesTest {

    private static final double DT = WeaponSystemTest.DT;
    private static final int W = WeaponSystemTest.W, H = WeaponSystemTest.H, FLOOR = WeaponSystemTest.FLOOR;
    private static final WeaponDef RIFLE = WeaponSystemTest.RIFLE;

    public static void runAllTests() throws Exception {
        Log.configure(LogLevel.OFF, Map.of(), null);
        try {
            testDeadLiesThenTomb();
            testStandingDeadFallsDown();
            testDeadWhileRising();
            testDeadInOwnTurn();
            testDeadInSecondShotWindow();
            testDrowned();
            testWaveDoesNotKill();
            testDeadCaptain();
            testEverybodyDead();
            testTombFalls();
            testTombSinks();
            testShotsPassThroughTomb();
        } finally {
            Log.configure(LogLevel.INFO, Map.of(), null);
        }
        System.out.println("TUTTI I TEST GRAVES PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    private static void kill(Scene c, Entity e, double fPush) {
        c.w.getComponent(e, HealthComponent.class).nHp = 1;
        c.x.explode(c.pos(e).getX() - 5, c.pos(e).getY(), 2, fPush, "", new Blow("granata", -1, e, 0.5, 1));
    }

    private static List<Entity> tombs(Scene c) {
        List<Entity> l = new ArrayList<>();
        c.w.each(ShapeRenderComponent.class, (e, s) -> l.add(e));
        return l;
    }

    private static void water(Scene c, double fRest) throws Exception {
        water(c, fRest, "");
    }

    /** @param mMore altre righe di map.properties */
    static void water(Scene c, double fRest, String mMore) throws Exception {
        WaterSettings ws = WaterSurfaceTest.settings("water.ambientBubblesPerSecond=0\n" + mMore);
        Log.configure(LogLevel.OFF, Map.of(), null);
        c.w.registerSystem(new WaterSystem(new WaterSurface(W, fRest, ws, DT), new ParticleSystem(100, 1), c.m, ws, PhysicsSettings.defaults(), c.ev));
    }

    private static void testDeadLiesThenTomb() {
        Scene c = new Scene(RIFLE);
        Entity b1 = c.s.alive(1).get(0);
        kill(c, b1, 1400);
        c.step(WeaponCommand.NONE);
        c.run(6);
        LogTest.assertTrue(c.ch(b1).bDead, "morto");
        LogTest.assertTrue(Math.abs(c.ch(b1).fTilt) > 70, "resta disteso: " + c.ch(b1).fTilt);
        LogTest.assertTrue(!Tumble.anyRising(c.w), "non si rialza");
        LogTest.assertEquals("A1", c.name(), "il turno di chi gioca continua");
        double x = c.pos(b1).getX();
        c.aim(300, 0);
        c.step(WeaponSystemTest.FIRE);
        c.untilPassed(12);
        LogTest.assertEquals(1, tombs(c).size(), "una lapide");
        LogTest.assertTrue(!c.w.isAlive(b1), "il corpo non c'e' piu'");
        TerrainCollisionTest.near(x, c.pos(tombs(c).get(0)).getX(), 1, "al suo posto");
        LogTest.assertEquals("B2", c.name(), "B1 saltato");
    }

    /** Una spinta debole non lo fa volare: cade comunque a terra. */
    private static void testStandingDeadFallsDown() {
        Scene c = new Scene(RIFLE);
        Entity b1 = c.s.alive(1).get(0);
        kill(c, b1, 0);
        c.run(1);
        LogTest.assertTrue(Math.abs(c.ch(b1).fTilt) > 70, "si accascia: " + c.ch(b1).fTilt);
    }

    private static void testDeadWhileRising() {
        Scene c = new Scene(RIFLE);
        Entity b1 = c.s.alive(1).get(0);
        c.x.explode(c.pos(b1).getX() - 5, c.pos(b1).getY(), 2, 1400, "");
        for (int i = 0; i < 2400 && !c.ch(b1).bRising; i++) c.step(WeaponCommand.NONE);
        c.run(0.3);
        LogTest.assertTrue(c.ch(b1).bRising, "si sta rialzando");
        kill(c, b1, 0);
        c.run(1);
        LogTest.assertTrue(!c.ch(b1).bRising && Math.abs(c.ch(b1).fTilt) > 70, "torna disteso: " + c.ch(b1).fTilt);
    }

    private static void testDeadInOwnTurn() {
        Scene c = new Scene(RIFLE);
        kill(c, c.s.active(), 0);
        c.step(WeaponCommand.NONE);
        LogTest.assertTrue(c.s.active() == null && !c.turn.canAct(), "non agisce piu'");
        c.untilPassed(8);
        LogTest.assertEquals("B1", c.name(), "tocca all'altra squadra");
        c.run(5);
        LogTest.assertEquals(1, c.nPassed, "una volta sola");
        LogTest.assertEquals(1, tombs(c).size(), "lapide");
    }

    private static void testDeadInSecondShotWindow() {
        Scene c = new Scene(RIFLE);
        c.aim(300, 0);
        c.step(WeaponSystemTest.FIRE);
        LogTest.assertEquals(Phase.FIRED, c.turn.phase(), "finestra aperta");
        kill(c, c.s.active(), 0);
        c.run(4);
        LogTest.assertEquals("B1", c.name(), "la finestra si chiude");
        LogTest.assertEquals(1, c.nPassed, "una volta sola");
    }

    private static void testDrowned() throws Exception {
        Scene c = new Scene(RIFLE);
        water(c, 600);
        TerrainCollisionTest.fill(c.m, 560, FLOOR, 640, H, TerrainMask.EMPTY);
        Entity b1 = c.s.alive(1).get(0);
        List<Hurt> l = new ArrayList<>();
        for (int i = 0; i < 600 && !c.ch(b1).bDead; i++) {
            c.step(WeaponCommand.NONE);
            c.ev.all().forEach(e -> { if (e instanceof Hurt h) l.add(h); });
        }
        LogTest.assertTrue(c.ch(b1).bDead && c.w.isAlive(b1), "morto appena sotto, mentre affonda");
        LogTest.assertEquals(0, l.size(), "l'acqua non conta come danno");
        c.s.next();
        LogTest.assertEquals("B2", c.name(), "saltato");
        LogTest.assertEquals(1, c.s.alive(1).size(), "non conta tra i vivi");
        Graves.bury(c.w, t -> 0xFFFFFFFF);
        LogTest.assertEquals(0, tombs(c).size(), "nessuna lapide");
        LogTest.assertTrue(c.w.isAlive(b1), "continua ad affondare");
    }

    /** Bagnato sopra il livello a riposo: WaterSystem non conta il tempo sott'acqua. */
    private static void testWaveDoesNotKill() throws Exception {
        Scene c = new Scene(RIFLE);
        Entity b1 = c.s.alive(1).get(0);
        WaterSettings ws = WaterSurfaceTest.settings("water.ambientBubblesPerSecond=0");
        Log.configure(LogLevel.OFF, Map.of(), null);
        WaterSurface s = new WaterSurface(W, FLOOR - 5, ws, DT);
        c.w.registerSystem(new WaterSystem(s, new ParticleSystem(100, 1), c.m, ws, PhysicsSettings.defaults(), c.ev));
        boolean bWet = false;
        for (int i = 0; i < 240; i++) {
            if (i % 20 == 0) s.impulse(c.pos(b1).getX(), -900, 30);
            c.step(WeaponCommand.NONE);
            bWet |= c.w.getComponent(b1, ecs.components.WaterBodyComponent.class).bSubmerged;
        }
        LogTest.assertTrue(bWet, "l'onda lo ha bagnato");
        LogTest.assertTrue(!c.ch(b1).bDead, "ma e' vivo");
    }

    private static void testDeadCaptain() {
        Scene c = new Scene(RIFLE);
        kill(c, c.s.alive(0).get(1), 0);
        c.run(1);
        for (int i = 0; i < 6; i++) {
            c.s.next();
            LogTest.assertTrue(!c.name().startsWith("A") || !c.s.activeIsCaptain(), "capitano morto");
        }
    }

    private static void testEverybodyDead() {
        Scene c = new Scene(RIFLE);
        for (int t = 0; t < 2; t++) for (Entity e : c.s.alive(t)) kill(c, e, 1400);
        c.run(12);
        LogTest.assertEquals(4, tombs(c).size(), "quattro lapidi");
        LogTest.assertEquals("-", c.name(), "nessuno di turno");
        LogTest.assertEquals(1, c.nPassed, "nessun giro a vuoto");
        LogTest.assertTrue(c.weapons.selected() == null, "nessuna arma");
    }

    private static Entity tomb(Scene c) {
        kill(c, c.s.alive(1).get(0), 0);
        c.run(1);
        Graves.bury(c.w, t -> 0xFF112233);
        c.run(1);
        return tombs(c).get(0);
    }

    private static void testTombFalls() {
        Scene c = new Scene(RIFLE);
        Entity e = tomb(c);
        LogTest.assertTrue(c.w.getComponent(e, SleepComponent.class).bAsleep, "ferma");
        double x = c.pos(e).getX(), y = c.pos(e).getY();
        c.x.explode(x, y + 20, 40, 2800, "");
        c.step(WeaponCommand.NONE);
        c.run(3);
        TerrainCollisionTest.near(x, c.pos(e).getX(), 25, "non spinta via");
        LogTest.assertTrue(c.pos(e).getY() > y + 20, "caduta nel cratere: " + (c.pos(e).getY() - y));
    }

    private static void testTombSinks() throws Exception {
        Scene c = new Scene(RIFLE);
        Entity e = tomb(c);
        water(c, 600);
        TerrainCollisionTest.fill(c.m, 560, FLOOR, 640, H, TerrainMask.EMPTY);
        c.aim(300, 0);
        c.step(WeaponSystemTest.FIRE);
        c.untilPassed(15);
        c.run(5);
        LogTest.assertTrue(!c.w.isAlive(e), "affondata");
    }

    private static void testShotsPassThroughTomb() {
        Scene c = new Scene(RIFLE);
        Entity e = tomb(c);
        Vector2D v = c.w.getComponent(e, TransformComponent.class).vPosition;
        LogTest.assertTrue(game.weapon.FigureHit.first(c.w, null, v.getX() - 100, v.getY(), 1, 0, 200, 0, 80) == null, "il colpo passa");
    }
}
