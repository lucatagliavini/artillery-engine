package tests;

import core.Settings;
import core.config.CharacterSettings;
import core.log.Log;
import core.log.LogLevel;
import ecs.Entity;
import ecs.World;
import ecs.components.CharacterComponent;
import ecs.components.CharacterComponent.State;
import ecs.components.TransformComponent;
import game.Bodies;
import game.weapon.WeaponDef;
import graphics.puppet.Gaze;
import graphics.puppet.PuppetParts.Face;
import graphics.puppet.PuppetPose;

import java.util.Map;

/** Test headless delle teste che seguono i colpi: quale colpo si guarda, chi si spaventa. */
public class GazeTest {

    private static final double HEIGHT = 80;

    public static void runAllTests() {
        Log.configure(LogLevel.OFF, Map.of(), null);
        try {
            Settings.load(Settings.DEFAULT_CONFIG_DIR, null);
            Log.configure(LogLevel.OFF, Map.of(), null);
            testTarget();
            testLook();
            testShocked();
            testThrower();
            testBlownKeepsPose();
        } finally {
            Settings.resetForTests();
            Log.configure(LogLevel.INFO, Map.of(), null);
        }
        System.out.println("TUTTI I TEST GAZE PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static WeaponDef weapon(String mId) {
        return Settings.weapons().get(mId).orElseThrow();
    }

    /** Personaggio a terra coi piedi a y = 311 (corpo in y = 300), rivolto a destra. */
    private static Entity character(World w, double x) {
        Entity e = Bodies.character(w, x, 300, Settings.teams().get(0).members().get(0), 0, CharacterSettings.defaults());
        w.getComponent(e, CharacterComponent.class).enter(State.GROUNDED);
        return e;
    }

    private static PuppetPose idle(World w, Entity e) {
        return PuppetPose.of(w.getComponent(e, CharacterComponent.class), false, 0, 0, 0, HEIGHT);
    }

    private static PuppetPose gaze(World w, Entity e) {
        return Gaze.of(w, HEIGHT).apply(e, w.getComponent(e, CharacterComponent.class), w.getComponent(e, TransformComponent.class).vPosition, idle(w, e));
    }

    /** Si guarda il colpo piu' vicino al suolo, mai i colpi non "watched". */
    private static void testTarget() {
        World w = new World();
        LogTest.assertTrue(Gaze.watchedTarget(w).isEmpty(), "nessun colpo");
        WeaponDef mBug = weapon("bug_critico"), mRifle = weapon("spara_ticket");
        LogTest.assertTrue(mBug.watched() && !mRifle.watched(), "configurazione delle armi");
        Bodies.projectile(w, 100, 900, 0, 0, mRifle, null, false);
        LogTest.assertTrue(Gaze.watchedTarget(w).isEmpty(), "il fucile non si guarda");
        Bodies.projectile(w, 200, 50, 0, 0, mBug, null, false);
        Bodies.projectile(w, 300, 120, 0, 0, mBug, null, false);
        LogTest.assertEquals(300.0, Gaze.watchedTarget(w).orElseThrow().getX(), "il piu' basso");
    }

    private static void testLook() {
        World w = new World();
        Entity e = character(w, 400);
        PuppetPose mIdle = idle(w, e);
        LogTest.assertEquals(mIdle, gaze(w, e), "senza colpi la posa non cambia");
        Entity mShot = Bodies.projectile(w, 900, 50, 0, 0, weapon("bug_critico"), null, false);
        PuppetPose p = gaze(w, e);
        LogTest.assertTrue(p.head() > 15 && p.head() < 40 && !p.mirrorHead(), "guarda in alto davanti: " + p.head());
        LogTest.assertEquals(mIdle.face(), p.face(), "lontano: faccia normale");
        w.getComponent(mShot, TransformComponent.class).vPosition.set(-100, 50);
        LogTest.assertTrue(gaze(w, e).mirrorHead(), "dietro: testa specchiata");
    }

    /** Raggio 40: si spaventa chi ha il colpo entro 80 px dalla figura (r 11 attorno all'asse). */
    private static void testShocked() {
        World w = new World();
        Entity e = character(w, 400);
        Entity mShot = Bodies.projectile(w, 400 + 11 + 70, 290, 0, 0, weapon("bug_critico"), null, false);
        LogTest.assertEquals(Face.SHOCKED, gaze(w, e).face(), "a 70 px");
        w.getComponent(mShot, TransformComponent.class).vPosition.set(400 + 11 + 90, 290);
        LogTest.assertEquals(Face.NORMAL, gaze(w, e).face(), "a 90 px");
        // Il piu' basso e' lontano, ma ne cade uno vicino.
        Bodies.projectile(w, 1000, 600, 0, 0, weapon("bug_critico"), null, false);
        w.getComponent(mShot, TransformComponent.class).vPosition.set(400, 200);
        LogTest.assertEquals(Face.SHOCKED, gaze(w, e).face(), "conta ogni colpo, non solo quello guardato");
    }

    /** Chi lancia non si spaventa del proprio colpo che parte, ma di quello che torna indietro si'. */
    private static void testThrower() {
        World w = new World();
        Entity e = character(w, 400);
        Entity mShot = Bodies.projectile(w, 450, 270, 500, -200, weapon("bug_critico"), e, false);
        LogTest.assertEquals(Face.NORMAL, gaze(w, e).face(), "si allontana");
        w.getComponent(mShot, ecs.components.VelocityComponent.class).vVelocity.set(-500, 100);
        LogTest.assertEquals(Face.SHOCKED, gaze(w, e).face(), "torna indietro");
    }

    /** Chi e' sbalzato rotola: la testa resta quella del volo. */
    private static void testBlownKeepsPose() {
        World w = new World();
        Entity e = character(w, 400);
        w.getComponent(e, CharacterComponent.class).enter(State.BLOWN);
        Bodies.projectile(w, -100, 50, 0, 0, weapon("bug_critico"), null, false);
        LogTest.assertEquals(idle(w, e), gaze(w, e), "sbalzato");
    }
}
