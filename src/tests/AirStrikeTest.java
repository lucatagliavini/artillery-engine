package tests;

import core.log.Log;
import core.log.LogLevel;
import ecs.World;
import ecs.components.AircraftComponent;
import ecs.components.ProjectileComponent;
import ecs.components.TransformComponent;
import ecs.systems.ExplosionSystem.Explosion;
import game.team.TurnFlow.Phase;
import game.weapon.AirStrikeBehavior;
import game.weapon.PlaneDef;
import game.weapon.WeaponCategory;
import game.weapon.WeaponCommand;
import game.weapon.WeaponDef;
import game.weapon.WeaponParams;
import game.weapon.WeaponSystem;
import terrain.TerrainMask;
import tests.WeaponSystemTest.Scene;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Test headless dell'incursione: punto scelto, bombe in fila, aereo che attraversa ed esce. */
public class AirStrikeTest {

    private static final int W = WeaponSystemTest.W, H = WeaponSystemTest.H;
    private static final WeaponCommand CLICK = new WeaponCommand(true, true, true, null, 0);
    private static final WeaponDef STRIKE = WeaponSystemTest.weapon("incursione", WeaponCategory.INCURSIONE, 1, 30, 2000,
            new WeaponParams.AirStrike(5, 40, new PlaneDef("aereo", 600, -40, 120)));

    public static void runAllTests() {
        Log.configure(LogLevel.OFF, Map.of(), null);
        testDropXs();
        testTargetClamped();
        testFiveBombsOnTarget();
        testFliesWithWind();
        testEdgeBombsStayInside();
        testSpaceDoesNotFire();
        testNoTargetNoShot();
        testAmmoUsedOnce();
        Log.configure(LogLevel.INFO, Map.of(), null);
        System.out.println("TUTTI I TEST AIRSTRIKE PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static AircraftComponent aircraft(World w) {
        AircraftComponent[] a = {null};
        w.each(AircraftComponent.class, (e, c) -> a[0] = c);
        return a[0];
    }

    private static int projectiles(World w) {
        int[] n = {0};
        w.each(ProjectileComponent.class, (e, p) -> n[0]++);
        return n[0];
    }

    private static void testDropXs() {
        LogTest.assertEquals("[920.0, 960.0, 1000.0, 1040.0, 1080.0]", Arrays.toString(AirStrikeBehavior.dropXs(1000, 5, 40)), "fila centrata");
        LogTest.assertEquals("[980.0, 1020.0]", Arrays.toString(AirStrikeBehavior.dropXs(1000, 2, 40)), "numero pari");
        LogTest.assertEquals("[1000.0]", Arrays.toString(AirStrikeBehavior.dropXs(1000, 1, 40)), "una sola");
    }

    private static void testTargetClamped() {
        LogTest.assertEquals(80.0, AirStrikeBehavior.clampTarget(10, 5, 40, W), "bordo sinistro");
        LogTest.assertEquals(80.0, AirStrikeBehavior.clampTarget(-500, 5, 40, W), "fuori mappa a sinistra");
        LogTest.assertEquals(W - 80.0, AirStrikeBehavior.clampTarget(W + 300, 5, 40, W), "fuori mappa a destra");
        LogTest.assertEquals(700.0, AirStrikeBehavior.clampTarget(700, 5, 40, W), "dentro");
        LogTest.assertEquals(W / 2.0, AirStrikeBehavior.clampTarget(10, 50, 500, W), "fila piu' larga della mappa: al centro");
    }

    private static void testFiveBombsOnTarget() {
        Scene c = new Scene(STRIKE);
        c.aim(750, 100);
        c.step(CLICK);
        LogTest.assertEquals(Phase.WAITING, c.turn.phase(), "sparato");
        LogTest.assertEquals(750.0, c.weapons.strikeX(), "punto scelto, per la camera");
        LogTest.assertEquals(1L, WeaponSystem.projectilesAlive(c.w), "l'aereo tiene fermo il turno");
        LogTest.assertTrue(WeaponSystem.strikeInbound(c.w), "in arrivo");
        while (projectiles(c.w) == 0) {
            LogTest.assertTrue(WeaponSystem.strikeInbound(c.w), "in arrivo finche' non sgancia");
            c.step(WeaponCommand.NONE);
        }
        LogTest.assertTrue(WeaponSystem.thrownShot(c.w) == null, "le bombe non si seguono: la camera sta sul punto scelto");
        LogTest.assertTrue(!WeaponSystem.strikeInbound(c.w), "prima bomba sganciata: la camera puo' tornare sul punto");
        int[] nMost = {0};
        LogTest.assertEquals(1, WeaponSystem.strikeBombs(c.w).size(), "prima bomba, per la camera");
        int nFollowed = 0;
        for (int i = 0; i < 600; i++) {
            c.step(WeaponCommand.NONE);
            nFollowed = Math.max(nFollowed, WeaponSystem.strikeBombs(c.w).size());
            nMost[0] = Math.max(nMost[0], projectiles(c.w));
        }
        LogTest.assertEquals(5, nMost[0], "cinque bombe in volo");
        LogTest.assertEquals(5, nFollowed, "la camera le vede tutte");
        LogTest.assertEquals(0, WeaponSystem.strikeBombs(c.w).size(), "tutte esplose");
        List<Double> l = c.explosions.stream().map(Explosion::x).sorted().toList();
        LogTest.assertEquals(5, l.size(), "cinque esplosioni");
        for (int i = 0; i < 5; i++) TerrainCollisionTest.near(670 + 40 * i, l.get(i), 6, "bomba " + i);
        LogTest.assertTrue(aircraft(c.w) == null, "aereo uscito e tolto");
        LogTest.assertEquals(0L, WeaponSystem.projectilesAlive(c.w), "niente in volo");
        if (c.nPassed == 0) c.untilPassed(12);
        LogTest.assertEquals("B1", c.name(), "turno passato");
    }

    private static void testFliesWithWind() {
        for (double fWind : new double[] {0, 0.5, -0.5}) {
            Scene c = new Scene(STRIKE);
            c.fWind = fWind;
            c.aim(750, 100);
            c.step(CLICK);
            LogTest.assertEquals(fWind < 0 ? -600.0 : 600.0, aircraft(c.w).fSpeed, "verso col vento " + fWind);
            c.run(6);
            List<Double> l = c.explosions.stream().map(Explosion::x).toList();
            LogTest.assertEquals(5, l.size(), "cinque bombe con vento " + fWind);
            LogTest.assertTrue(fWind < 0 ? l.getFirst() > l.getLast() : l.getFirst() < l.getLast(), "cadono in ordine di volo");
        }
    }

    /** Mappa coi bordi indistruttibili di 8 px come quelle vere; clic all'estremo sinistro. */
    private static void testEdgeBombsStayInside() {
        Scene c = new Scene(STRIKE);
        TerrainCollisionTest.fill(c.m, 0, 0, W, 8, TerrainMask.BEDROCK);
        TerrainCollisionTest.fill(c.m, 0, 0, 8, H, TerrainMask.BEDROCK);
        TerrainCollisionTest.fill(c.m, W - 8, 0, W, H, TerrainMask.BEDROCK);
        c.aim(-200, 100);
        c.step(CLICK);
        c.run(6);
        LogTest.assertEquals(5, c.explosions.size(), "nessuna bomba persa");
        for (Explosion e : c.explosions) {
            LogTest.assertTrue(e.x() >= 8 && e.x() < 200 && e.y() > 300, "a terra dentro la mappa: " + e.x() + ", " + e.y());
        }
    }

    private static void testSpaceDoesNotFire() {
        Scene c = new Scene(STRIKE);
        c.aim(750, 100);
        c.step(WeaponSystemTest.FIRE);
        LogTest.assertEquals(Phase.AIMING, c.turn.phase(), "lo spazio non sceglie il punto");
    }

    private static void testNoTargetNoShot() {
        Scene c = new Scene(STRIKE);
        c.step(CLICK);
        LogTest.assertEquals(Phase.AIMING, c.turn.phase(), "senza punto non parte");
        LogTest.assertEquals(STRIKE, c.weapons.selected(), "e non consuma munizioni");
        LogTest.assertTrue(Double.isNaN(c.weapons.strikeX()), "nessun punto");
    }

    private static void testAmmoUsedOnce() {
        Scene c = new Scene(WeaponSystemTest.RIFLE, STRIKE);
        c.step(new WeaponCommand(false, false, false, WeaponCategory.INCURSIONE, 0));
        LogTest.assertEquals(STRIKE, c.weapons.selected(), "categoria scelta");
        c.aim(750, 100);
        c.step(CLICK);
        LogTest.assertEquals(STRIKE, c.weapons.selected(), "resta in mano fino al cambio");
        LogTest.assertEquals(0, c.arsenals.get(0).ammo(STRIKE), "finita");
        LogTest.assertEquals(1, c.arsenals.get(1).ammo(STRIKE), "l'altra squadra ha ancora la sua");
        c.run(0.1);
        c.turn.reset();
        c.s.next();
        c.s.next();
        c.step(WeaponCommand.NONE);
        LogTest.assertEquals(WeaponSystemTest.RIFLE, c.weapons.selected(), "senza munizioni si passa a un'altra arma");
        LogTest.assertTrue(Double.isNaN(c.weapons.strikeX()), "il punto vale per un turno");
    }
}
