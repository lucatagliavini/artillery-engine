package tests;

import core.config.CharacterSettings;
import core.config.CharacterSheet;
import core.config.PhysicsSettings;
import core.log.Log;
import core.log.LogLevel;
import ecs.Entity;
import ecs.World;
import ecs.components.CharacterComponent;
import game.Bodies;
import game.weapon.DirectBehavior;
import game.weapon.DirectBehavior.Hit;
import game.weapon.FigureHit;
import terrain.TerrainMask;

import java.util.Map;

/** Test headless del colpo diretto: il primo ostacolo lungo il raggio, terreno o personaggio. */
public class DirectBehaviorTest {

    private static final double HEIGHT = 80, RANGE = 2000, Y = 200;

    public static void runAllTests() {
        Log.configure(LogLevel.OFF, Map.of(), null);
        testCharacterBeforeWall();
        testWallBeforeCharacter();
        testShooterNotHit();
        testNothingHit();
        testWholeFigure();
        testCrouchedIsLower();
        testFigureDistance();
        Log.configure(LogLevel.INFO, Map.of(), null);
        System.out.println("TUTTI I TEST DIRECTBEHAVIOR PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    /** Aria con un muro da x=300 a 310; il personaggio che spara sta in (50, Y). */
    private static final class Scene {
        final TerrainMask m = new TerrainMask(1000, 400);
        final World w = TerrainCollisionTest.world(this.m, PhysicsSettings.defaults());
        final Entity shooter = this.character(50, Y);

        Entity character(double x, double y) {
            CharacterSheet s = new CharacterSheet("t", "Test", "", "", "", 0, 0, 1.0, 3, 3, 3, 3, 3, 3);
            return Bodies.character(this.w, x, y, s, 0, CharacterSettings.defaults());
        }

        Scene wall() {
            TerrainCollisionTest.fill(this.m, 300, 0, 310, 400, TerrainMask.DIRT);
            return this;
        }

        Hit trace(double y, double fAim) {
            return DirectBehavior.trace(this.w, this.m, this.shooter, 50, y, fAim, RANGE, HEIGHT);
        }
    }

    private static void testCharacterBeforeWall() {
        Scene s = new Scene().wall();
        Entity e = s.character(200, Y);
        Hit h = s.trace(Y, 0);
        LogTest.assertEquals(e, h.character(), "colpisce il personaggio");
        TerrainCollisionTest.near(200 - Bodies.CHARACTER_RADIUS, h.x(), 0.5, "sul suo bordo");
    }

    private static void testWallBeforeCharacter() {
        Scene s = new Scene().wall();
        s.character(400, Y);
        Hit h = s.trace(Y, 0);
        LogTest.assertTrue(h.character() == null && h.terrain(), "colpisce il muro");
        TerrainCollisionTest.near(300, h.x(), 0.5, "punto sul muro");
    }

    private static void testShooterNotHit() {
        LogTest.assertTrue(new Scene().wall().trace(Y, 0).character() == null, "chi spara e' escluso");
    }

    private static void testNothingHit() {
        Scene s = new Scene();
        // Verso il basso: sotto la mappa non c'e' terreno.
        Hit h = s.trace(Y, Math.PI / 2);
        LogTest.assertTrue(h.character() == null && !h.terrain(), "niente");
        TerrainCollisionTest.near(Y + RANGE, h.y(), 0.5, "fine del raggio");
    }

    /** Il cerchio di collisione sta ai piedi: un colpo al petto o alla testa vale lo stesso. */
    private static void testWholeFigure() {
        Scene s = new Scene();
        Entity e = s.character(200, Y);
        double fFeet = Y + Bodies.CHARACTER_RADIUS;
        LogTest.assertEquals(e, s.trace(fFeet - 40, 0).character(), "petto");
        LogTest.assertEquals(e, s.trace(fFeet - 76, 0).character(), "testa");
        LogTest.assertTrue(s.trace(fFeet - 84, 0).character() == null, "sopra la testa");
        LogTest.assertTrue(s.trace(fFeet + 3, 0).character() == null, "sotto i piedi");
    }

    private static void testCrouchedIsLower() {
        Scene s = new Scene();
        Entity e = s.character(200, Y);
        s.w.getComponent(e, CharacterComponent.class).bCrouched = true;
        double fFeet = Y + Bodies.CHARACTER_RADIUS;
        LogTest.assertTrue(s.trace(fFeet - 76, 0).character() == null, "abbassato: il colpo alla testa passa sopra");
        LogTest.assertEquals(e, s.trace(fFeet - 25, 0).character(), "il busto no");
    }

    private static void testFigureDistance() {
        TerrainCollisionTest.near(89, FigureHit.distance(0, 50, 1, 0, 100, 0, 100, 11, 200), 1e-6, "lato");
        TerrainCollisionTest.near(39, FigureHit.distance(100, -50, 0, 1, 100, 0, 100, 11, 200), 1e-6, "dall'alto");
        LogTest.assertTrue(FigureHit.distance(0, 50, 1, 0, 100, 0, 100, 11, 80) == Double.POSITIVE_INFINITY, "troppo lontano");
        LogTest.assertTrue(FigureHit.distance(0, 50, -1, 0, 100, 0, 100, 11, 200) == Double.POSITIVE_INFINITY, "alle spalle");
        LogTest.assertTrue(FigureHit.distance(100, 50, 1, 0, 100, 0, 100, 11, 200) == 0, "gia' dentro");
    }
}
