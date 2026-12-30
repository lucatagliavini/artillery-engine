package tests;

import core.config.CharacterSettings;
import core.config.CharacterSheet;
import core.log.Log;
import core.log.LogLevel;
import ecs.Entity;
import ecs.World;
import ecs.components.CharacterComponent;
import ecs.components.CharacterComponent.State;
import game.Bodies;
import game.weapon.FigureHit;

import java.util.Map;

/** Altezza del punto colpito e distanza dalla figura, coi piedi a quota 500 e una figura alta 80 px. */
public class FigureHitTest {

    private static final double X = 200, FEET = 500, HEIGHT = 80;

    public static void runAllTests() {
        Log.configure(LogLevel.OFF, Map.of(), null);
        try {
            testHeightAt();
            testGap();
        } finally {
            Log.configure(LogLevel.INFO, Map.of(), null);
        }
        System.out.println("TUTTI I TEST FIGUREHIT PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static Entity character(World w) {
        Entity e = Bodies.character(w, X, FEET - Bodies.CHARACTER_RADIUS, new CharacterSheet("t", "Test", "", "", "", 0, 0, 1.0, 3, 3, 3, 3, 3, 3), 0, CharacterSettings.defaults());
        w.getComponent(e, CharacterComponent.class).state = State.GROUNDED;
        return e;
    }

    private static void testHeightAt() {
        World w = new World();
        Entity e = character(w);
        CharacterComponent c = w.getComponent(e, CharacterComponent.class);
        TerrainCollisionTest.near(0.9375, FigureHit.heightAt(w, e, 425, HEIGHT), 1e-9, "testa");
        TerrainCollisionTest.near(0, FigureHit.heightAt(w, e, FEET, HEIGHT), 1e-9, "piedi");
        TerrainCollisionTest.near(1, FigureHit.heightAt(w, e, 400, HEIGHT), 1e-9, "sopra la testa: limitata");
        TerrainCollisionTest.near(0, FigureHit.heightAt(w, e, 510, HEIGHT), 1e-9, "sotto i piedi: limitata");
        c.bCrouched = true;
        TerrainCollisionTest.near(40.0 / 48, FigureHit.heightAt(w, e, 460, HEIGHT), 1e-9, "abbassato");
        c.enter(State.BLOWN);
        LogTest.assertTrue(Double.isNaN(FigureHit.heightAt(w, e, 495, HEIGHT)), "sbalzato: nessuna zona");
    }

    private static void testGap() {
        World w = new World();
        Entity e = character(w);
        TerrainCollisionTest.near(19, FigureHit.gap(w, e, X + 30, 460, HEIGHT), 1e-9, "di lato");
        TerrainCollisionTest.near(10, FigureHit.gap(w, e, X, 410, HEIGHT), 1e-9, "sopra la testa");
        TerrainCollisionTest.near(0, FigureHit.gap(w, e, X + 5, 450, HEIGHT), 1e-9, "dentro");
    }
}
