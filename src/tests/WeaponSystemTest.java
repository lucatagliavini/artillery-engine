package tests;

import animation.AnimationLibrary;
import core.Settings;
import game.character.RiseRules;
import core.config.CharacterSettings;
import core.config.CharacterSheet;
import core.config.DamageRules;
import core.config.ExplosionSettings;
import core.config.PhysicsSettings;
import core.config.TeamSettings;
import core.config.WeaponRules;
import core.log.Log;
import core.log.LogLevel;
import ecs.Entity;
import ecs.World;
import ecs.components.CharacterComponent;
import ecs.components.CharacterComponent.State;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;
import ecs.systems.ExplosionSystem;
import ecs.systems.LifetimeSystem;
import ecs.systems.MotionSystem;
import ecs.systems.PhysicsEvents;
import ecs.systems.TerrainCollisionSystem;
import game.Bodies;
import game.character.CharacterCommand;
import game.character.CharacterControllerSystem;
import game.character.CharacterStateSystem;
import game.damage.DamageSystem;
import game.damage.Graves;
import game.team.SpawnPlanner.Spot;
import game.team.Squads;
import game.team.TurnFlow;
import game.team.TurnFlow.Phase;
import game.weapon.AircraftSystem;
import game.weapon.ProjectileSystem;
import game.weapon.TeamArsenal;
import game.weapon.WeaponCategory;
import game.weapon.WeaponCommand;
import game.weapon.WeaponDef;
import game.weapon.WeaponParams;
import game.weapon.WeaponSystem;
import math.Vector2D;
import terrain.TerrainMask;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

/** Test headless di scelta e sparo delle armi, coi sistemi veri della partita e il turno che passa da solo. */
public class WeaponSystemTest {

    static final double DT = TerrainCollisionTest.DT;
    static final int W = 1600, H = 800, FLOOR = 500;
    static final WeaponCommand FIRE = new WeaponCommand(true, true, false, null, 0);
    static final WeaponCommand HELD = new WeaponCommand(true, false, false, null, 0);

    static final WeaponDef RIFLE = weapon("fucile", WeaponCategory.ARMA, -1, 8, 300, new WeaponParams.Direct(2, 5, 2000));
    static final WeaponDef OTHER = weapon("altro", WeaponCategory.ARMA, -1, 8, 300, new WeaponParams.Direct(1, 5, 2000));

    public static void runAllTests() {
        Log.configure(LogLevel.OFF, Map.of(), null);
        testTwoShotsThenTurnPasses();
        testHeldButtonDoesNotFire();
        testNoChangeAfterShot();
        testHitCharacterFliesAway();
        testDirectHitIsSignalled();
        testSmallHole();
        testWindowExpires();
        testLastRoundClosesWindow();
        testNoFireInAir();
        testCaptainWeapon();
        testShooterRemovedInWindow();
        testPointBlank();
        testCheats();
        testShotAge();
        testNoWalkInWindow();
        testFlashStaysWithShooter();
        testInfiniteAmmoBringsBackEmptyWeapon();
        testNoFireWhileJumpStarts();
        testBulkResistsPush();
        testPushLimited();
        testActiveRemovedBeforeShot();
        Log.configure(LogLevel.INFO, Map.of(), null);
        System.out.println("TUTTI I TEST WEAPONSYSTEM PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    static WeaponDef weapon(String mId, WeaponCategory c, int nAmmo, double fRadius, double fPush, WeaponParams p) {
        WeaponDef.Kind k = switch (p) {
            case WeaponParams.Direct d -> WeaponDef.Kind.DIRECT;
            case WeaponParams.Thrown t -> WeaponDef.Kind.THROWN;
            case WeaponParams.AirStrike a -> WeaponDef.Kind.AIR_STRIKE;
        };
        return new WeaponDef(mId, mId, c, k, nAmmo, 20, 0, 0, 0, 0, "standard", fRadius, fPush, false, mId.startsWith("capo"), p, Path.of("."));
    }

    /** Pianura con due squadre da due (A1 x=300, B1 x=600, A2 x=900, B2 x=1200) gia' a terra; i secondi hanno braccio e stazza 5. */
    static final class Scene {
        final TerrainMask m = new TerrainMask(W, H);
        final World w = new World();
        final PhysicsEvents ev = new PhysicsEvents();
        final ExplosionSystem x;
        final Squads s;
        final TurnFlow turn = new TurnFlow(8);
        final List<TeamArsenal> arsenals = new ArrayList<>();
        final WeaponSystem weapons;
        final List<ExplosionSystem.Explosion> explosions = new ArrayList<>();
        final DamageSystem damage;
        DamageRules rules = DamageSystemTest.RULES;
        CharacterCommand mMove = CharacterCommand.NONE;
        WeaponCommand mWeapon = WeaponCommand.NONE;
        double fWind = 0;
        double fBarrel = 10;
        int nPassed = 0;

        Scene(WeaponDef... mWeapons) {
            TerrainCollisionTest.fill(this.m, 0, FLOOR, W, H, TerrainMask.DIRT);
            PhysicsSettings ps = PhysicsSettings.defaults();
            ExplosionSettings d = ExplosionSettings.defaults();
            CharacterSettings cs = CharacterSettings.defaults();
            this.x = new ExplosionSystem(this.m, d, new Random(7), () -> 0, (e, n) -> this.explosions.add(e), this.ev);
            this.s = new Squads(this.w, List.of(team("A"), team("B")), List.of(new Spot(0, 300, FLOOR - 20), new Spot(1, 600, FLOOR - 20),
                    new Spot(0, 900, FLOOR - 20), new Spot(1, 1200, FLOOR - 20)), cs);
            for (int i = 0; i < 2; i++) {
                this.arsenals.add(new TeamArsenal(List.of(mWeapons).stream().filter(a -> !a.captainOnly()).toList(),
                        List.of(mWeapons).stream().filter(WeaponDef::captainOnly).findFirst()));
            }
            this.weapons = new WeaponSystem(this.s, this.arsenals, this.turn, WeaponRules.defaults(), cs, this.m, this.x, this.ev,
                    () -> this.mWeapon, () -> this.mMove.aimX(), () -> this.fWind, a -> this.fBarrel);
            this.w.registerSystem(this.ev);
            this.w.registerSystem(new CharacterControllerSystem(this.m, cs, e -> e.equals(this.s.active()) ? this.turn.allowed(this.mMove) : CharacterCommand.NONE));
            this.w.registerSystem(this.weapons);
            this.w.registerSystem(new AircraftSystem(this.m));
            this.w.registerSystem(new MotionSystem(ps, () -> this.fWind));
            this.w.registerSystem(new TerrainCollisionSystem(this.m, ps, this.ev));
            this.w.registerSystem(new ProjectileSystem(this.ev, this.x, cs.height()));
            this.w.registerSystem(this.x);
            this.damage = new DamageSystem(this.ev, this.x, () -> this.rules, cs.height(), 2);
            this.w.registerSystem(this.damage);
            this.w.registerSystem(new CharacterStateSystem(cs, this.ev, this.s::active, new RiseRules(AnimationLibrary.load(Settings.ANIMATIONS_DIR))));
            this.w.registerSystem(new LifetimeSystem());
            this.run(1);
        }

        private static TeamSettings team(String n) {
            List<CharacterSheet> l = new ArrayList<>();
            for (int i = 1; i <= 2; i++) l.add(new CharacterSheet(n + i, n + i, "", "", "", 0, 0, 1.0, 3, 3, 3, 3, i == 2 ? 5 : 3, i == 2 ? 5 : 3));
            return new TeamSettings(n, 0, l, n + "2", "");
        }

        /** Uno step con questo comando delle armi. */
        void step(WeaponCommand c) {
            this.mWeapon = c;
            this.w.update(DT);
            if (!this.turn.advance(this.w, this.s, this.ev.all(), WeaponSystem.projectilesAlive(this.w) > 0, false, DT)) return;
            Graves.bury(this.w, this.s::color);
            this.s.next();
            this.nPassed++;
        }

        void run(double fSeconds) {
            for (int i = 0; i < Math.round(fSeconds / DT); i++) this.step(WeaponCommand.NONE);
        }

        /** Secondi fino al passaggio del turno; fallisce oltre fMax. */
        double untilPassed(double fMax) {
            int n = this.nPassed;
            for (double t = 0; t < fMax; t += DT) {
                this.step(WeaponCommand.NONE);
                if (this.nPassed > n) return t;
            }
            throw new AssertionError("turno non passato in " + fMax + " s");
        }

        void aim(double x, double y) {
            this.mMove = new CharacterCommand(0, false, false, x, y);
        }

        CharacterComponent ch(Entity e) {
            return this.w.getComponent(e, CharacterComponent.class);
        }

        Vector2D pos(Entity e) {
            return this.w.getComponent(e, TransformComponent.class).vPosition;
        }

        String name() {
            return this.s.active() == null ? "-" : this.ch(this.s.active()).mSheet.name();
        }
    }

    private static void testTwoShotsThenTurnPasses() {
        Scene c = new Scene(RIFLE);
        c.aim(300, 0);
        c.step(FIRE);
        LogTest.assertEquals(Phase.FIRED, c.turn.phase(), "primo colpo: resta il secondo");
        c.run(1);
        LogTest.assertEquals("A1", c.name(), "ancora lui");
        c.step(FIRE);
        LogTest.assertTrue(!c.turn.canAct(), "secondo colpo: finito");
        c.run(6);
        LogTest.assertEquals("B1", c.name(), "tocca all'altra squadra");
        LogTest.assertEquals(1, c.nPassed, "passato una volta sola");
        c.step(FIRE);
        LogTest.assertEquals(Phase.FIRED, c.turn.phase(), "i colpi ripartono da zero");
    }

    private static void testHeldButtonDoesNotFire() {
        Scene c = new Scene(RIFLE);
        for (int i = 0; i < 60; i++) c.step(HELD);
        LogTest.assertEquals(Phase.AIMING, c.turn.phase(), "tasto tenuto dal turno prima: non spara");
    }

    private static void testNoChangeAfterShot() {
        Scene c = new Scene(RIFLE, OTHER);
        c.step(new WeaponCommand(false, false, false, null, 1));
        LogTest.assertEquals(OTHER, c.weapons.selected(), "prima dello sparo si cambia");
        c.step(new WeaponCommand(false, false, false, null, 1));
        c.step(FIRE);
        c.step(new WeaponCommand(false, false, false, null, 1));
        LogTest.assertEquals(RIFLE, c.weapons.selected(), "dopo lo sparo no");
    }

    private static void testHitCharacterFliesAway() {
        Scene c = new Scene(RIFLE);
        Entity b1 = c.s.alive(1).get(0);
        c.aim(600, FLOOR - 40);
        c.step(WeaponCommand.NONE);
        // Senza oscillazione il colpo orizzontale al petto arriva di sicuro.
        c.step(FIRE);
        LogTest.assertEquals(State.BLOWN, c.ch(b1).state, "colpito: vola via");
        c.run(0.2);
        LogTest.assertTrue(c.pos(b1).getX() > 610, "spinto lungo il colpo: " + c.pos(b1).getX());
        LogTest.assertEquals(0, c.explosions.size(), "nessun buco se colpisce un personaggio");
    }

    /** Per gli effetti: chi e' stato colpito, dove e in che verso; sul terreno niente. */
    private static void testDirectHitIsSignalled() {
        for (int nDir : new int[] {1, -1}) {
            Scene c = new Scene(RIFLE);
            Entity mShooter = c.s.active();
            Entity mHit = c.s.alive(1).get(0);
            if (nDir < 0) c.pos(mShooter).set(900 - 60, c.pos(mShooter).getY());
            c.aim(600, FLOOR - 40);
            c.step(WeaponCommand.NONE);
            c.step(FIRE);
            List<PhysicsEvents.Struck> l = struck(c);
            LogTest.assertEquals(1, l.size(), "un solo colpo segnalato, verso " + nDir);
            LogTest.assertEquals(mHit, l.get(0).entity(), "chi e' stato colpito");
            LogTest.assertEquals((double) nDir, Math.signum(l.get(0).dirX()), "verso del colpo");
            TerrainCollisionTest.near(600 - nDir * Bodies.CHARACTER_RADIUS, l.get(0).x(), 1, "sul bordo della figura");
        }
        Scene c = new Scene(RIFLE);
        c.aim(420, FLOOR);
        c.step(FIRE);
        LogTest.assertEquals(0, struck(c).size(), "terreno: nessun personaggio colpito");
    }

    private static List<PhysicsEvents.Struck> struck(Scene c) {
        return c.ev.all().stream().filter(e -> e instanceof PhysicsEvents.Struck).map(e -> (PhysicsEvents.Struck) e).toList();
    }

    private static void testSmallHole() {
        Scene c = new Scene(RIFLE);
        long n = c.m.solidCount();
        c.aim(420, FLOOR);
        c.step(FIRE);
        long nHole = n - c.m.solidCount();
        LogTest.assertTrue(nHole > 30 && nHole < 250, "buco piccolo: " + nHole);
        LogTest.assertEquals(State.GROUNDED, c.ch(c.s.active()).state, "chi spara non viene spinto");
    }

    private static void testWindowExpires() {
        Scene c = new Scene(RIFLE);
        c.aim(300, 0);
        c.step(FIRE);
        double f = c.untilPassed(12);
        LogTest.assertTrue(f > 4.9, "la finestra resta aperta 5 s: " + f);
        LogTest.assertEquals("B1", c.name(), "poi passa");
    }

    private static void testLastRoundClosesWindow() {
        Scene c = new Scene(weapon("contato", WeaponCategory.ARMA, 1, 8, 300, new WeaponParams.Direct(2, 5, 2000)));
        c.step(FIRE);
        LogTest.assertTrue(!c.turn.canAct(), "ultima munizione: niente secondo colpo");
        LogTest.assertEquals("contato", c.weapons.selected().id(), "l'arma usata resta in mano");
        c.untilPassed(8);
    }

    private static void testNoFireInAir() {
        Scene c = new Scene(RIFLE);
        c.mMove = new CharacterCommand(0, true, false, 300, 0);
        c.run(0.1);
        c.mMove = CharacterCommand.NONE;
        c.run(0.2);
        LogTest.assertEquals(State.AIRBORNE, c.ch(c.s.active()).state, "in salto");
        c.step(FIRE);
        LogTest.assertEquals(Phase.AIMING, c.turn.phase(), "in aria non si spara");
    }

    private static void testCaptainWeapon() {
        WeaponDef mBoss = weapon("capo", WeaponCategory.ARMA, -1, 8, 300, new WeaponParams.Direct(1, 5, 2000));
        Scene c = new Scene(RIFLE, mBoss);
        WeaponCommand mNext = new WeaponCommand(false, false, false, null, 1);
        c.step(mNext);
        LogTest.assertEquals(RIFLE, c.weapons.selected(), "A1 non e' il capitano");
        c.s.next();
        c.s.next();
        LogTest.assertEquals("A2", c.name(), "capitano");
        c.step(mNext);
        LogTest.assertEquals(mBoss, c.weapons.selected(), "arma del capitano");
    }

    /** Nemico piu' vicino della bocca dell'arma: il colpo non lo scavalca. */
    private static void testPointBlank() {
        Scene c = new Scene(RIFLE);
        c.fBarrel = 40;
        Entity b1 = c.s.alive(1).get(0);
        c.pos(b1).set(318, c.pos(b1).getY());
        c.aim(600, FLOOR - 40);
        c.step(WeaponCommand.NONE);
        c.step(FIRE);
        LogTest.assertEquals(State.BLOWN, c.ch(b1).state, "colpito a bruciapelo");
    }

    private static void testCheats() {
        WeaponDef mOne = weapon("contato", WeaponCategory.ARMA, 1, 8, 300, new WeaponParams.Direct(1, 5, 2000));
        Scene c = new Scene(mOne);
        LogTest.assertEquals(1, c.weapons.ammo(), "colpi rimasti");
        c.weapons.toggleInfiniteAmmo();
        LogTest.assertTrue(c.weapons.rules().infiniteAmmo() && c.weapons.ammo() == -1, "munizioni infinite");
        c.aim(420, FLOOR);
        c.step(FIRE);
        LogTest.assertEquals(1, c.arsenals.get(0).ammo(mOne), "non consuma");
        c.weapons.toggleInfiniteAmmo();
        c.weapons.toggleInfiniteTime();
        LogTest.assertTrue(!c.weapons.rules().infiniteAmmo() && c.weapons.rules().infiniteTime(), "si spengono uno alla volta");
    }

    private static void testShotAge() {
        Scene c = new Scene(RIFLE);
        LogTest.assertTrue(c.weapons.shotAge() > 100, "nessuno sparo");
        c.aim(300, 0);
        c.step(FIRE);
        LogTest.assertTrue(c.weapons.shotAge() < 0.02, "appena sparato");
        c.run(0.5);
        TerrainCollisionTest.near(0.5, c.weapons.shotAge(), 0.02, "tempo dallo sparo");
    }

    /** Nella finestra del secondo colpo si mira soltanto (design generale, sez. 5.7). */
    private static void testNoWalkInWindow() {
        Scene c = new Scene(RIFLE);
        c.aim(300, 0);
        c.step(FIRE);
        c.mMove = new CharacterCommand(1, true, false, 900, FLOOR - 40);
        c.run(1);
        LogTest.assertEquals(Phase.FIRED, c.turn.phase(), "finestra aperta");
        TerrainCollisionTest.near(300, c.pos(c.s.active()).getX(), 0.01, "non cammina");
        LogTest.assertEquals(State.GROUNDED, c.ch(c.s.active()).state, "non salta");
        LogTest.assertTrue(Math.abs(c.ch(c.s.active()).fAimBase) < 0.1, "ma mira");
    }

    /** Colpo in aria a mondo fermo: la fiammata si vede in mano a chi ha sparato, mai al successivo. */
    private static void testFlashStaysWithShooter() {
        Scene c = new Scene(OTHER);
        c.aim(300, 0);
        c.step(FIRE);
        LogTest.assertEquals("A1", c.name(), "il turno non passa nello step dello sparo");
        LogTest.assertTrue(c.weapons.shotAge() < 0.02, "fiammata di chi ha sparato");
        double f = c.untilPassed(2);
        LogTest.assertTrue(f > 0.12, "tempo per vedere la fiammata: " + f);
        LogTest.assertEquals("B1", c.name(), "successivo");
        LogTest.assertTrue(c.weapons.shotAge() > 100, "nessuna fiammata in mano al successivo");
    }

    private static void testInfiniteAmmoBringsBackEmptyWeapon() {
        WeaponDef mOne = weapon("contato", WeaponCategory.ARMA, 1, 8, 300, new WeaponParams.Direct(1, 5, 2000));
        Scene c = new Scene(mOne);
        c.arsenals.get(0).consume(mOne, false);
        LogTest.assertTrue(c.weapons.selected() == null, "finita");
        c.weapons.toggleInfiniteAmmo();
        LogTest.assertEquals(mOne, c.weapons.selected(), "col trucco torna");
        c.aim(300, 0);
        c.step(FIRE);
        LogTest.assertEquals(Phase.WAITING, c.turn.phase(), "e spara");
        LogTest.assertEquals(0, c.arsenals.get(0).ammo(mOne), "senza cambiare le munizioni vere");
    }

    private static void testNoFireWhileJumpStarts() {
        Scene c = new Scene(RIFLE);
        c.mMove = new CharacterCommand(0, true, false, 300, 0);
        c.step(WeaponCommand.NONE);
        c.mMove = CharacterCommand.NONE;
        c.step(FIRE);
        LogTest.assertEquals(Phase.AIMING, c.turn.phase(), "mentre carica il salto non si spara");
        c.run(0.2);
        LogTest.assertEquals(State.AIRBORNE, c.ch(c.s.active()).state, "il salto parte");
    }

    /** Velocita' data dal colpo diretto a chi viene colpito nell'ultimo step. */
    private static double pushed(Scene c) {
        for (PhysicsEvents.Event e : c.ev.all()) if (e instanceof PhysicsEvents.Pushed p) return p.speed();
        throw new AssertionError("nessuno colpito");
    }

    private static void testBulkResistsPush() {
        Scene a = new Scene(RIFLE);
        a.aim(600, FLOOR - 40);
        a.step(WeaponCommand.NONE);
        a.step(FIRE);
        TerrainCollisionTest.near(300, pushed(a), 0.01, "stazza 3: spinta dell'arma");
        Scene b = new Scene(RIFLE);
        b.s.next();
        b.s.next();
        b.aim(1200, FLOOR - 40);
        b.step(WeaponCommand.NONE);
        b.step(FIRE);
        TerrainCollisionTest.near(300 / 1.3, pushed(b), 0.01, "stazza 5: vola meno");
    }

    private static void testPushLimited() {
        Scene c = new Scene(weapon("cannone", WeaponCategory.ARMA, -1, 8, 20000, new WeaponParams.Direct(1, 5, 2000)));
        Entity b1 = c.s.alive(1).get(0);
        c.aim(600, FLOOR - 40);
        c.step(WeaponCommand.NONE);
        c.step(FIRE);
        double v = c.w.getComponent(b1, VelocityComponent.class).vVelocity.length();
        LogTest.assertTrue(v > 1000 && v < ExplosionSettings.defaults().maxSpeed() + 20, "limite delle esplosioni: " + v);
    }

    /** Chi cade fuori prima di sparare cede il turno: va segnalato, la camera deve andare sul successivo. */
    private static void testActiveRemovedBeforeShot() {
        Scene c = new Scene(RIFLE);
        c.pos(c.s.active()).set(300, H + 100);
        c.run(0.5);
        LogTest.assertEquals("B1", c.name(), "tocca al successivo");
        LogTest.assertEquals(1, c.nPassed, "cambio segnalato una volta");
    }

    private static void testShooterRemovedInWindow() {
        Scene c = new Scene(RIFLE);
        c.aim(300, 0);
        c.step(FIRE);
        c.pos(c.s.active()).set(300, H + 100);
        LogTest.assertTrue(c.untilPassed(8) < 4, "chi sparava e' caduto: la finestra si chiude");
        LogTest.assertEquals("B1", c.name(), "tocca a uno solo");
        LogTest.assertEquals(1, c.nPassed, "una volta sola");
    }
}
