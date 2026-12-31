package tests;

import core.config.DamageRules;
import core.config.DamageRules.WeaponDamage;
import core.config.DamageRules.Zone;
import core.log.Log;
import core.log.LogLevel;
import ecs.Entity;
import ecs.components.CharacterComponent;
import ecs.components.HealthComponent;
import ecs.components.VelocityComponent;
import ecs.systems.PhysicsEvents.Hurt;
import game.Bodies;
import game.damage.Blow;
import game.weapon.DirectBehavior;
import game.weapon.ShotContext;
import game.weapon.WeaponCategory;
import game.weapon.WeaponCommand;
import game.weapon.WeaponDef;
import game.weapon.WeaponParams;
import math.Vector2D;
import tests.WeaponSystemTest.Scene;

import java.util.List;
import java.util.Map;

/** Vita tolta da armi ed esplosioni, coi sistemi veri: piedi a quota 500, figure alte 80 px. */
public class DamageSystemTest {

    private static final int FLOOR = WeaponSystemTest.FLOOR;
    private static final WeaponDef RIFLE = WeaponSystemTest.RIFLE;
    private static final WeaponDef GRENADE = WeaponSystemTest.weapon("granata", WeaponCategory.ESPLOSIVO, -1, 40, 2800,
            new WeaponParams.Thrown(900, 1.2, false));
    static final DamageRules RULES = rules(Double.NaN);

    public static void runAllTests() {
        Log.configure(LogLevel.OFF, Map.of(), null);
        try {
            testRifleZones();
            testCrouched();
            testGrenadeOnHead();
            testNearExplosion();
            testDamageRadius();
            testFriendlyFire();
            testDealtIsWhatWasTaken();
            testStrikeAfterCallerIsGone();
            testTwoExplosionsInOneStep();
            testMotionUnchanged();
            testMaxHealth();
        } finally {
            Log.configure(LogLevel.INFO, Map.of(), null);
        }
        System.out.println("TUTTI I TEST DAMAGESYSTEM PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    /** Fucile da 25 e granata da 45, coi moltiplicatori di serie. */
    private static DamageRules rules(double fGrenadeRadius) {
        return new DamageRules(new WeaponDamage(25, 1.5, 1, 0.75, Double.NaN), 0.25, 0.44,
                Map.of("granata", new WeaponDamage(45, 1.5, 1, 0.75, fGrenadeRadius)));
    }

    private static int hp(Scene c, Entity e) {
        return c.w.getComponent(e, HealthComponent.class).nHp;
    }

    private static List<Hurt> hurts(Scene c) {
        return c.ev.all().stream().filter(e -> e instanceof Hurt).map(e -> (Hurt) e).toList();
    }

    /** Esplosione della granata, senza spinta: non sposta chi si misura. */
    private static void explode(Scene c, double x, double y, int nTeam) {
        c.x.explode(x, y, 40, 0, "standard", new Blow("granata", nTeam, null, Double.NaN, 1));
    }

    private static void testRifleZones() {
        Map<Integer, Integer> mExpected = Map.of(FLOOR - 70, 38, FLOOR - 48, 25, FLOOR - 15, 19);
        mExpected.forEach((y, nDamage) -> {
            Scene c = new Scene(RIFLE);
            Entity b1 = c.s.alive(1).get(0);
            // Vicino, cosi' l'oscillazione della mira non cambia zona.
            c.pos(b1).set(370, c.pos(b1).getY());
            c.aim(370, y);
            c.step(WeaponCommand.NONE);
            c.step(WeaponSystemTest.FIRE);
            LogTest.assertEquals(100 - nDamage, hp(c, b1), "colpo a quota " + y);
            LogTest.assertEquals(1, hurts(c).size(), "un danno solo");
            LogTest.assertEquals(0, hurts(c).get(0).team(), "squadra che ha sparato");
            LogTest.assertEquals(nDamage, c.damage.dealt(0), "danni della squadra");
        });
    }

    private static void testCrouched() {
        Scene c = new Scene(RIFLE);
        Entity a1 = c.s.active(), b1 = c.s.alive(1).get(0);
        c.ch(b1).bCrouched = true;
        double y = FLOOR - 0.9 * 48;
        new DirectBehavior((WeaponParams.Direct) RIFLE.params()).fire(new ShotContext(c.w, c.m, c.x, c.ev, a1, 500, y, 0, RIFLE, 0, 0, 80, 1), 1);
        c.damage.update(c.w, WeaponSystemTest.DT);
        LogTest.assertEquals(62, hp(c, b1), "testa di chi e' abbassato");
    }

    private static void testGrenadeOnHead() {
        Scene c = new Scene(GRENADE);
        Entity b1 = c.s.alive(1).get(0);
        Bodies.projectile(c.w, 600, 380, 0, 300, GRENADE, c.s.active(), false);
        c.run(0.5);
        LogTest.assertEquals(32, hp(c, b1), "centrato in testa: 68, una volta sola");
    }

    private static void testNearExplosion() {
        double[][] mCases = {{20, 23}, {40, 0}, {0, 45}};
        for (double[] k : mCases) {
            Scene c = new Scene(GRENADE);
            Entity b1 = c.s.alive(1).get(0);
            explode(c, c.pos(b1).getX() + Bodies.CHARACTER_RADIUS + k[0], FLOOR - 40, 0);
            c.step(WeaponCommand.NONE);
            LogTest.assertEquals(100 - (int) k[1], hp(c, b1), "a " + k[0] + " px");
            for (Hurt h : hurts(c)) LogTest.assertTrue(h.zone() == null, "vicinanza: nessuna zona");
        }
    }

    private static void testDamageRadius() {
        Scene c = new Scene(GRENADE);
        c.rules = rules(80);
        Entity b1 = c.s.alive(1).get(0);
        explode(c, c.pos(b1).getX() + Bodies.CHARACTER_RADIUS + 40, FLOOR - 40, 0);
        c.step(WeaponCommand.NONE);
        LogTest.assertEquals(77, hp(c, b1), "raggio del danno diverso dal cratere");
    }

    private static void testFriendlyFire() {
        Scene c = new Scene(GRENADE);
        Entity a1 = c.s.active(), a2 = c.s.alive(0).get(1);
        explode(c, 300, FLOOR - 40, 0);
        explode(c, 900, FLOOR - 40, 0);
        c.step(WeaponCommand.NONE);
        LogTest.assertEquals(55, hp(c, a1), "se stesso");
        LogTest.assertEquals(55, hp(c, a2), "compagno");
        LogTest.assertEquals(0, c.damage.dealt(0), "non contano per lo spareggio");
    }

    private static void testDealtIsWhatWasTaken() {
        Scene c = new Scene(GRENADE);
        Entity b1 = c.s.alive(1).get(0);
        c.w.getComponent(b1, HealthComponent.class).nHp = 10;
        explode(c, 600, FLOOR - 40, 0);
        c.step(WeaponCommand.NONE);
        LogTest.assertEquals(0, hp(c, b1), "mai sotto zero");
        LogTest.assertEquals(10, c.damage.dealt(0), "conta la vita tolta davvero");
        LogTest.assertEquals(10, hurts(c).get(0).amount(), "numero mostrato");
    }

    /** Chi ha chiamato l'incursione non c'e' piu' quando cadono le bombe. */
    private static void testStrikeAfterCallerIsGone() {
        Scene c = new Scene(GRENADE);
        Entity a1 = c.s.active();
        Bodies.aircraft(c.w, 0, -40, 600, 60, new double[] {600}, GRENADE, a1);
        c.w.destroyEntity(a1);
        c.run(4);
        LogTest.assertTrue(c.damage.dealt(0) > 0, "danni alla squadra di chi l'ha chiamata");
    }

    private static void testTwoExplosionsInOneStep() {
        Scene c = new Scene(GRENADE);
        Entity b1 = c.s.alive(1).get(0);
        for (int nLeft : new int[] {10, 0}) {
            explode(c, 600, FLOOR - 40, 0);
            explode(c, 600, FLOOR - 40, 0);
            c.step(WeaponCommand.NONE);
            LogTest.assertEquals(nLeft, hp(c, b1), "due esplosioni insieme");
        }
        LogTest.assertEquals(100, c.damage.dealt(0), "non piu' della vita che aveva");
    }

    /** Il danno non cambia la fisica. */
    private static void testMotionUnchanged() {
        Vector2D[] v = new Vector2D[2];
        for (int i = 0; i < 2; i++) {
            Scene c = new Scene(GRENADE);
            Entity b1 = c.s.alive(1).get(0);
            c.x.explode(580, FLOOR - 5, 40, 1400, "standard", i == 0 ? null : new Blow("granata", 0, null, Double.NaN, 0.5));
            c.run(0.5);
            v[i] = c.w.getComponent(b1, VelocityComponent.class).vVelocity;
            LogTest.assertEquals(i == 0, hp(c, b1) == 100, "senza Blow nessun danno");
        }
        LogTest.assertTrue(v[0].getX() == v[1].getX() && v[0].getY() == v[1].getY(), "stesso volo");
    }

    private static void testMaxHealth() {
        ecs.World w = new ecs.World();
        core.config.CharacterSettings s = core.config.CharacterSettings.defaults();
        int[] mExpected = {70, 85, 100, 115, 130};
        for (int n = 1; n <= 5; n++) {
            Entity e = Bodies.character(w, 0, 0, new core.config.CharacterSheet("t", "T", "", "", "", 0, 0, 1.0, n, 3, 3, 3, 3, 3), 0, s);
            LogTest.assertEquals(mExpected[n - 1], w.getComponent(e, HealthComponent.class).nMax, "vita " + n);
        }
    }
}
