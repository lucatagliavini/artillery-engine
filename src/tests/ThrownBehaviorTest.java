package tests;

import core.config.CharacterSettings;
import core.config.PhysicsSettings;
import core.config.WaterSettings;
import core.log.Log;
import core.log.LogLevel;
import ecs.Entity;
import ecs.World;
import ecs.components.CharacterComponent.State;
import ecs.components.ProjectileComponent;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;
import ecs.systems.WaterSystem;
import effects.ParticleSystem;
import game.Bodies;
import game.character.CharacterControllerSystem;
import game.team.TurnFlow.Phase;
import game.weapon.WeaponCategory;
import game.weapon.WeaponCommand;
import game.weapon.WeaponDef;
import game.weapon.WeaponParams;
import game.weapon.WeaponSystem;
import math.Vector2D;
import terrain.TerrainMask;
import tests.WeaponSystemTest.Scene;
import water.WaterSurface;

import java.util.Map;

/** Test headless delle armi lanciate: carica, volo, esplosione al primo impatto, colpi persi. */
public class ThrownBehaviorTest {

    private static final double DT = WeaponSystemTest.DT;
    private static final int W = WeaponSystemTest.W, H = WeaponSystemTest.H, FLOOR = WeaponSystemTest.FLOOR;
    /** Altezza della spalla di chi sta in piedi sul pavimento. */
    private static final double SHOULDER = FLOOR - Bodies.CHARACTER_RADIUS - CharacterControllerSystem.aimHeight(CharacterSettings.defaults());
    private static final WeaponDef GRENADE = grenade("granata", true);
    private static final WeaponDef NO_WIND = grenade("granata2", false);

    public static void runAllTests() throws Exception {
        Log.configure(LogLevel.OFF, Map.of(), null);
        testExplodesOnWall();
        testChargeSetsSpeed();
        testFullChargeFiresAlone();
        testHeldButtonDoesNotCharge();
        testNoChangeWhileCharging();
        testChargeLostWhenBlown();
        testExplodesOnCharacter();
        testFallsBackOnShooter();
        testLostBelowMap();
        testLostInWater();
        testWind();
        testGravityFlattens();
        testExplosionDoesNotMoveProjectiles();
        testShooterRemovedWhileFlying();
        testArmSetsRange();
        testLowTunnel();
        Log.configure(LogLevel.INFO, Map.of(), null);
        System.out.println("TUTTI I TEST THROWNBEHAVIOR PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    private static WeaponDef grenade(String mId, boolean bWind) {
        return WeaponSystemTest.weapon(mId, WeaponCategory.ESPLOSIVO, -1, 40, 2800, new WeaponParams.Thrown(900, 1.2, bWind));
    }

    /** Proiettile in volo; null se non c'e'. */
    private static Entity projectile(World w) {
        Entity[] e = {null};
        w.each(ProjectileComponent.class, (mEntity, p) -> e[0] = mEntity);
        return e[0];
    }

    private static Vector2D speed(Scene c) {
        return c.w.getComponent(projectile(c.w), VelocityComponent.class).vVelocity;
    }

    /** Tiene premuto per fSeconds e lascia: il proiettile parte nell'ultimo step. */
    private static void launch(Scene c, double fSeconds) {
        c.step(WeaponSystemTest.FIRE);
        for (int i = 1; i < Math.round(fSeconds / DT); i++) c.step(WeaponSystemTest.HELD);
        c.step(WeaponCommand.NONE);
    }

    private static void clear(Scene c, int x0, int x1) {
        TerrainCollisionTest.fill(c.m, x0, 0, x1, H, TerrainMask.EMPTY);
    }

    private static void testExplodesOnWall() {
        Scene c = new Scene(GRENADE);
        TerrainCollisionTest.fill(c.m, 450, 0, 520, FLOOR, TerrainMask.DIRT);
        c.aim(2000, SHOULDER);
        launch(c, 1.0);
        LogTest.assertEquals(Phase.WAITING, c.turn.phase(), "sparato");
        for (int i = 0; i < 120 && c.explosions.isEmpty(); i++) c.step(WeaponCommand.NONE);
        LogTest.assertEquals(1, c.explosions.size(), "esplode al primo impatto");
        TerrainCollisionTest.near(450, c.explosions.getFirst().x(), 5, "nel punto di contatto");
        LogTest.assertTrue(!c.m.isSolid(455, (int) c.explosions.getFirst().y()), "cratere");
        LogTest.assertEquals(0L, WeaponSystem.projectilesAlive(c.w), "proiettile tolto");
        c.untilPassed(12);
        LogTest.assertEquals("B1", c.name(), "turno passato");
    }

    private static void testChargeSetsSpeed() {
        Scene c = new Scene(GRENADE);
        c.aim(300, -1000);
        c.step(WeaponSystemTest.FIRE);
        for (int i = 1; i < 72; i++) c.step(WeaponSystemTest.HELD);
        TerrainCollisionTest.near(0.5, c.weapons.charge(), 0.02, "carica a meta' tempo");
        LogTest.assertTrue(projectile(c.w) == null, "non parte finche' si tiene premuto");
        c.step(WeaponCommand.NONE);
        TerrainCollisionTest.near(450, speed(c).length(), 20, "meta' velocita'");
        LogTest.assertTrue(c.weapons.charge() == 0, "carica azzerata");
    }

    private static void testFullChargeFiresAlone() {
        Scene c = new Scene(GRENADE);
        c.aim(300, -1000);
        c.step(WeaponSystemTest.FIRE);
        int n = 1;
        for (; n < 400 && projectile(c.w) == null; n++) c.step(WeaponSystemTest.HELD);
        TerrainCollisionTest.near(1.2, n * DT, 0.03, "parte da sola a carica piena");
        TerrainCollisionTest.near(900, speed(c).length(), 20, "velocita' massima");
    }

    /** Braccio 3 = velocita' dell'arma; ogni punto vale character.statStep. */
    private static void testArmSetsRange() {
        Scene c = new Scene(GRENADE);
        c.s.next();
        c.s.next();
        c.aim(900, -1000);
        c.step(WeaponSystemTest.FIRE);
        for (int i = 0; i < 400 && projectile(c.w) == null; i++) c.step(WeaponSystemTest.HELD);
        TerrainCollisionTest.near(900 * 1.3, speed(c).length(), 20, "braccio 5: lancia piu' forte");
    }

    /** Galleria piu' bassa delle spalle: il colpo parte sotto il soffitto, non dentro la roccia. */
    private static void testLowTunnel() {
        for (int nGap : new int[] {30, 40, 48}) {
            Scene c = new Scene(GRENADE);
            TerrainCollisionTest.fill(c.m, 0, 0, 560, FLOOR - nGap, TerrainMask.DIRT);
            c.aim(2000, SHOULDER);
            launch(c, 1.0);
            c.run(0.08);
            LogTest.assertEquals(0, c.explosions.size(), "non esplode in mano, galleria di " + nGap);
            LogTest.assertTrue(c.pos(projectile(c.w)).getX() > 340, "in volo, galleria di " + nGap);
        }
    }

    private static void testHeldButtonDoesNotCharge() {
        Scene c = new Scene(GRENADE);
        for (int i = 0; i < 60; i++) c.step(WeaponSystemTest.HELD);
        LogTest.assertTrue(c.weapons.charge() == 0 && projectile(c.w) == null, "tasto tenuto dal turno prima: non carica");
    }

    private static void testNoChangeWhileCharging() {
        Scene c = new Scene(GRENADE, NO_WIND);
        c.step(WeaponSystemTest.FIRE);
        c.step(new WeaponCommand(true, false, false, WeaponCategory.ARMA, 1));
        LogTest.assertEquals(GRENADE, c.weapons.selected(), "non si cambia arma mentre si carica");
    }

    private static void testChargeLostWhenBlown() {
        Scene c = new Scene(GRENADE);
        c.step(WeaponSystemTest.FIRE);
        for (int i = 0; i < 30; i++) c.step(WeaponSystemTest.HELD);
        c.x.explode(280, FLOOR - 5, 40, 2800);
        for (int i = 0; i < 5; i++) c.step(WeaponSystemTest.HELD);
        LogTest.assertEquals(State.BLOWN, c.ch(c.s.alive(0).get(0)).state, "sbalzato");
        LogTest.assertTrue(c.weapons.charge() == 0, "carica persa");
        c.step(WeaponCommand.NONE);
        LogTest.assertEquals(Phase.AIMING, c.turn.phase(), "non ha sparato");
    }

    private static void testExplodesOnCharacter() {
        Scene c = new Scene(GRENADE);
        c.aim(600, SHOULDER - 40);
        launch(c, 1.1);
        for (int i = 0; i < 120 && c.explosions.isEmpty(); i++) c.step(WeaponCommand.NONE);
        TerrainCollisionTest.near(585, c.explosions.getFirst().x(), 8, "esplode addosso al personaggio");
        LogTest.assertTrue(c.explosions.getFirst().y() < FLOOR - 15, "non sul terreno dietro: " + c.explosions.getFirst().y());
    }

    private static void testFallsBackOnShooter() {
        Scene c = new Scene(GRENADE);
        c.aim(300, -1000);
        c.run(0.1);
        launch(c, 0.5);
        c.run(0.2);
        LogTest.assertEquals(0, c.explosions.size(), "non esplode in mano a chi spara");
        c.run(2);
        LogTest.assertEquals(1, c.explosions.size(), "ricade ed esplode");
    }

    /** Oltre il terreno non c'e' fondo: niente esplosione e il turno passa comunque. */
    private static void testLostBelowMap() {
        Scene c = new Scene(GRENADE);
        clear(c, 700, W);
        c.run(2);
        c.aim(1300, SHOULDER - 1000);
        LogTest.assertTrue(WeaponSystem.thrownShot(c.w) == null, "prima del lancio niente da seguire");
        launch(c, 0.9);
        LogTest.assertEquals(1L, WeaponSystem.projectilesAlive(c.w), "in volo");
        LogTest.assertTrue(WeaponSystem.thrownShot(c.w) != null, "colpo da seguire con la camera");
        double fFrom = WeaponSystem.thrownShot(c.w).getX();
        c.run(0.2);
        LogTest.assertTrue(WeaponSystem.thrownShot(c.w).getX() > fFrom + 20, "la posizione e' quella del colpo");
        c.untilPassed(8);
        LogTest.assertTrue(WeaponSystem.thrownShot(c.w) == null, "finito: niente da seguire");
        LogTest.assertEquals(0, c.explosions.size(), "nessuna esplosione");
        LogTest.assertEquals(0L, WeaponSystem.projectilesAlive(c.w), "tolto");
        LogTest.assertEquals("B1", c.name(), "turno passato");
    }

    private static void testLostInWater() throws Exception {
        Scene c = new Scene(GRENADE);
        clear(c, 700, W);
        c.run(2);
        WaterSettings ws = WaterSurfaceTest.settings("water.ambientBubblesPerSecond=0");
        Log.configure(LogLevel.OFF, Map.of(), null);
        WaterSurface mSurface = new WaterSurface(W, 600, ws, DT);
        c.w.registerSystem(new WaterSystem(mSurface, new ParticleSystem(100, 1), c.m, ws, PhysicsSettings.defaults(), c.ev));
        c.aim(1300, SHOULDER - 1000);
        launch(c, 0.9);
        c.untilPassed(12);
        LogTest.assertEquals(0, c.explosions.size(), "affonda senza esplodere");
        LogTest.assertEquals(0L, WeaponSystem.projectilesAlive(c.w), "tolto");
    }

    private static double landingX(WeaponDef d, double fWind) {
        Scene c = new Scene(d);
        c.fWind = fWind;
        c.aim(1000, SHOULDER - 1400);
        launch(c, 0.8);
        c.run(0.8);
        return c.w.getComponent(projectile(c.w), TransformComponent.class).vPosition.getX();
    }

    private static void testWind() {
        TerrainCollisionTest.near(landingX(NO_WIND, -1), landingX(NO_WIND, 1), 2, "wind=false: stessa traiettoria");
        LogTest.assertTrue(landingX(GRENADE, 1) - landingX(GRENADE, -1) > 20, "wind=true: il vento la sposta");
    }

    /** Un razzo cade meno di una granata lanciata uguale: la velocita' verso il basso cresce in proporzione alla gravita'. */
    private static void testGravityFlattens() {
        double fFull = drop(NO_WIND), fRocket = drop(WeaponSystemTest.weapon("razzo", WeaponCategory.ESPLOSIVO, -1, 40, 2800,
                new WeaponParams.Thrown(900, 1.2, false, 0.35, true)));
        LogTest.assertTrue(fFull > 20, "la granata cade: " + fFull);
        TerrainCollisionTest.near(0.35, fRocket / fFull, 0.02, "caduta in proporzione");
    }

    /** Velocita' verso il basso guadagnata in 0.3 s da un colpo in orizzontale (px/s); la pendenza iniziale oscilla con la mira. */
    private static double drop(WeaponDef d) {
        Scene c = new Scene(d);
        c.aim(1000, SHOULDER);
        launch(c, 0.5);
        double v = c.w.getComponent(projectile(c.w), VelocityComponent.class).vVelocity.getY();
        c.run(0.3);
        return c.w.getComponent(projectile(c.w), VelocityComponent.class).vVelocity.getY() - v;
    }

    private static void testExplosionDoesNotMoveProjectiles() {
        Scene c = new Scene(GRENADE);
        Entity e = Bodies.projectile(c.w, 450, 200, 0, 0, GRENADE, c.s.active(), false);
        c.x.explode(430, 200, 40, 2800);
        c.step(WeaponCommand.NONE);
        TerrainCollisionTest.near(0, c.w.getComponent(e, VelocityComponent.class).vVelocity.getX(), 1e-9, "le bombe vicine non si spostano a vicenda");
    }

    private static void testShooterRemovedWhileFlying() {
        Scene c = new Scene(GRENADE);
        c.aim(800, SHOULDER - 700);
        launch(c, 1.0);
        c.pos(c.s.active()).set(300, H + 100);
        c.untilPassed(15);
        c.run(6);
        LogTest.assertEquals(1, c.nPassed, "il turno passa una volta sola");
        LogTest.assertEquals("B1", c.name(), "al primo dell'altra squadra");
    }
}
