package tests;

import core.config.ConfigLoader;
import core.config.MapSettings;
import core.log.Log;
import core.log.LogLevel;
import game.character.Walker;
import game.character.Walker.Result;
import math.Vector2D;
import terrain.TerrainGenerator;
import terrain.TerrainMask;
import terrain.TerrainQuery;

import java.nio.file.Path;
import java.util.Map;
import java.util.function.IntUnaryOperator;

/** Test headless della camminata sulla maschera. */
public class WalkerTest {

    private static final double R = 11.0, STEP = 0.6, MAX_STEP = 10.0;
    private static final int W = 600, H = 400, FLOOR = 300;
    private static final int RAYS = 18;

    public static void runAllTests() {
        testFlat();
        testGentleSlope();
        testSteepSlopeBlocks();
        testStep();
        testTallWall();
        testLowCeiling();
        testCliff();
        testDownhill();
        testBlockedLeavesPosition();
        testNeverInside();
        System.out.println("TUTTI I TEST WALKER PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    /** Terreno pieno sotto la quota data per ogni colonna. */
    private static TerrainMask ground(IntUnaryOperator mTop) {
        TerrainMask m = new TerrainMask(W, H);
        for (int x = 0; x < W; x++) for (int y = mTop.applyAsInt(x); y < H; y++) m.set(x, y, TerrainMask.DIRT);
        return m;
    }

    /** Salita (o discesa, con gradi negativi) da x=100 a x=300, piana prima e dopo. */
    private static TerrainMask slope(double fDegrees) {
        double t = Math.tan(Math.toRadians(fDegrees));
        return ground(x -> (int) Math.round(200 - t * (Math.max(100, Math.min(300, x)) - 100)) + (fDegrees > 0 ? 100 : 0));
    }

    /** Fa fino a nSteps passi; si ferma al primo che non e' MOVED. */
    private static Result walk(TerrainMask m, Vector2D v, int nDir, int nSteps) {
        Result r = Result.MOVED;
        for (int i = 0; i < nSteps && r == Result.MOVED; i++) {
            r = Walker.step(m, v, R, nDir, STEP, MAX_STEP);
            LogTest.assertTrue(TerrainQuery.touch(m, v.getX(), v.getY(), R, 0.0, RAYS) == null, "dentro la roccia in " + v.getX() + ", " + v.getY());
            if (r == Result.MOVED) {
                LogTest.assertTrue(TerrainQuery.supported(m, v.getX(), v.getY(), R, 1.0), "senza appoggio in " + v.getX() + ", " + v.getY());
            }
        }
        return r;
    }

    private static Vector2D on(double x, double fTop) {
        return new Vector2D(x, fTop - R - 0.01);
    }

    private static void testFlat() {
        for (int nDir : new int[]{1, -1}) {
            Vector2D v = on(200, FLOOR);
            LogTest.assertEquals(Result.MOVED, walk(ground(x -> FLOOR), v, nDir, 100), "piano");
            LogTest.assertTrue(Math.abs(v.getX() - 200 - nDir * 60) < 1e-6, "strada in piano: " + v.getX());
            LogTest.assertTrue(Math.abs(v.getY() - (FLOOR - R)) < 0.05, "quota in piano: " + v.getY());
        }
    }

    private static void testGentleSlope() {
        Vector2D v = on(70, FLOOR);
        LogTest.assertEquals(Result.MOVED, walk(slope(25), v, 1, 450), "salita di 25 gradi");
        LogTest.assertTrue(v.getX() > 330 && v.getY() < 200, "arriva in cima: " + v.getX() + ", " + v.getY());
    }

    private static void testSteepSlopeBlocks() {
        Vector2D v = on(70, FLOOR);
        LogTest.assertEquals(Result.BLOCKED, walk(slope(60), v, 1, 450), "salita di 60 gradi");
        LogTest.assertTrue(FLOOR - R - v.getY() < 11, "salito di " + (FLOOR - R - v.getY()));
    }

    private static void testStep() {
        Vector2D v = on(70, FLOOR);
        LogTest.assertEquals(Result.MOVED, walk(ground(x -> x < 150 ? FLOOR : FLOOR - 8), v, 1, 250), "gradino di 8");
        LogTest.assertTrue(v.getX() > 200 && Math.abs(v.getY() - (FLOOR - 8 - R)) < 0.05, "sopra il gradino: " + v.getY());
        v = on(70, FLOOR);
        TerrainMask mHigh = ground(x -> x < 150 ? FLOOR : FLOOR - 14);
        LogTest.assertEquals(Result.BLOCKED, walk(mHigh, v, 1, 250), "gradino di 14");
        double x = v.getX();
        walk(mHigh, v, 1, 50);
        LogTest.assertEquals(x, v.getX(), "x ferma davanti al gradino");
    }

    private static void testTallWall() {
        Vector2D v = on(70, FLOOR);
        LogTest.assertEquals(Result.BLOCKED, walk(ground(x -> x < 150 ? FLOOR : FLOOR - 100), v, 1, 250), "muro");
        LogTest.assertTrue(v.getX() <= 150 - R && v.getX() > 150 - 2 * R - 2, "si ferma vicino al muro: " + v.getX());
        LogTest.assertTrue(Math.abs(v.getY() - (FLOOR - R)) < 0.05, "resta a terra: " + v.getY());
    }

    private static void testLowCeiling() {
        TerrainMask m = ground(x -> FLOOR);
        TerrainCollisionTest.fill(m, 150, 100, 250, FLOOR - 18, TerrainMask.DIRT);
        Vector2D v = on(70, FLOOR);
        LogTest.assertEquals(Result.BLOCKED, walk(m, v, 1, 250), "soffitto basso");
        LogTest.assertTrue(v.getX() < 150, "fermo prima del soffitto: " + v.getX());
    }

    private static void testCliff() {
        Vector2D v = on(70, FLOOR);
        LogTest.assertEquals(Result.FALLING, walk(ground(x -> x < 150 ? FLOOR : H), v, 1, 400), "precipizio");
        LogTest.assertTrue(v.getX() > 150 && v.getX() < 150 + R + 1, "cade oltre il bordo: " + v.getX());
    }

    private static void testDownhill() {
        Vector2D v = on(70, 200);
        LogTest.assertEquals(Result.MOVED, walk(slope(-30), v, 1, 450), "discesa di 30 gradi");
        LogTest.assertTrue(v.getX() > 330 && v.getY() > 290, "arriva in fondo: " + v.getX() + ", " + v.getY());
    }

    private static void testBlockedLeavesPosition() {
        TerrainMask m = ground(x -> x < 150 ? FLOOR : FLOOR - 100);
        Vector2D v = on(150 - R - 0.1, FLOOR);
        double x = v.getX(), y = v.getY();
        LogTest.assertEquals(Result.BLOCKED, Walker.step(m, v, R, 1, STEP, MAX_STEP), "a ridosso del muro");
        LogTest.assertTrue(x == v.getX() && y == v.getY(), "posizione invariata");
    }

    /** Avanti e indietro sulle mappe vere: mai dentro la roccia (lo controlla walk), sempre appoggiato. */
    private static void testNeverInside() {
        Log.configure(LogLevel.OFF, Map.of(), null);
        MapSettings s = MapSettings.from(ConfigLoader.load(Path.of("non-esiste", "map.properties")));
        double fTravelled = 0.0;
        for (long nSeed = 1; nSeed <= 10; nSeed++) {
            TerrainMask m = TerrainGenerator.generate(3840, 1080, nSeed, s);
            for (int nStart : new int[]{900, 1900, 2900}) {
                for (int nDir : new int[]{1, -1}) {
                    double fDrop = TerrainQuery.sweep(m, nStart, 60, R, 0, 1, 1000);
                    if (fDrop == Double.POSITIVE_INFINITY) continue;
                    Vector2D v = new Vector2D(nStart, 60 + fDrop - 0.01);
                    walk(m, v, nDir, 1000);
                    fTravelled += Math.abs(v.getX() - nStart);
                }
            }
        }
        Log.configure(LogLevel.INFO, Map.of(), null);
        System.out.printf("  strada media prima di fermarsi: %.0f px su 600%n", fTravelled / 60);
        LogTest.assertTrue(fTravelled > 0, "nessuno ha camminato");
    }
}
