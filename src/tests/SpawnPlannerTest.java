package tests;

import animation.AnimationLibrary;
import core.Settings;
import game.character.RiseRules;
import core.config.CharacterSettings;
import core.config.CharacterSettings.SpawnMode;
import core.config.CharacterSheet;
import core.config.ConfigLoader;
import core.config.MapSettings;
import core.config.PhysicsSettings;
import core.log.Log;
import core.log.LogLevel;
import ecs.Entity;
import ecs.World;
import ecs.components.CharacterComponent;
import ecs.components.CharacterComponent.State;
import ecs.components.TransformComponent;
import ecs.systems.PhysicsEvents;
import game.Bodies;
import game.character.CharacterStateSystem;
import game.team.SpawnPlanner;
import game.team.SpawnPlanner.Spot;
import terrain.TerrainGenerator;
import terrain.TerrainMask;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Test headless dei punti di caduta delle squadre. */
public class SpawnPlannerTest {

    private static final double R = Bodies.CHARACTER_RADIUS, WATER_Y = 940.0;
    private static final int W = 3840, H = 1080;

    public static void runAllTests() {
        Log.configure(LogLevel.OFF, Map.of(), null);
        testHundredSeeds();
        testDropsStayDry();
        testGrouped();
        testCrowdedMap();
        testCrowdedGrouped();
        testNoLand();
        testSameSeed();
        testCentralArea();
        Log.configure(LogLevel.INFO, Map.of(), null);
        System.out.println("TUTTI I TEST SPAWNPLANNER PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static MapSettings defaults() {
        return MapSettings.from(ConfigLoader.load(Path.of("non-esiste", "map.properties")));
    }

    private static List<Spot> plan(TerrainMask m, SpawnMode mMode, long nSeed) {
        return SpawnPlanner.plan(m, WATER_Y, mMode, 4, 120, 1.0, R, new Random(nSeed));
    }

    private static double minGap(List<Spot> mSpots) {
        double f = 1e9;
        for (Spot a : mSpots) for (Spot b : mSpots) if (a != b) f = Math.min(f, Math.abs(a.x() - b.x()));
        return f;
    }

    /** Prima cella solida sotto il posto. */
    private static int surface(TerrainMask m, Spot s) {
        int y = (int) s.y();
        while (!m.isSolid((int) s.x(), y)) y++;
        return y;
    }

    /** Mare con una sola isola piatta, larga nWidth. */
    private static TerrainMask island(int nWidth) {
        TerrainMask m = new TerrainMask(W, H);
        TerrainCollisionTest.fill(m, 1000, 600, 1000 + nWidth, H, TerrainMask.DIRT);
        return m;
    }

    private static void testHundredSeeds() {
        MapSettings ms = defaults();
        for (int nSeed = 1; nSeed <= 100; nSeed++) {
            TerrainMask m = TerrainGenerator.generate(W, H, nSeed, ms);
            List<Spot> l = plan(m, SpawnMode.RANDOM, nSeed);
            LogTest.assertEquals(8, l.size(), "posti, seed " + nSeed);
            LogTest.assertTrue(minGap(l) >= 120, "distanza, seed " + nSeed + ": " + minGap(l));
            for (int i = 0; i < 8; i++) {
                LogTest.assertEquals(i % 2, l.get(i).team(), "squadre alternate");
                LogTest.assertTrue(surface(m, l.get(i)) <= WATER_Y - 30, "all'asciutto, seed " + nSeed);
            }
        }
    }

    /** Caduta vera, sulle mappe di default e su quelle della configurazione del gioco. */
    private static void testDropsStayDry() {
        MapSettings[] mMaps = {defaults(), MapSettings.from(ConfigLoader.load(Path.of("resources", "config", "map.properties")))};
        CharacterSheet mSheet = new CharacterSheet("t", "Test", "", "", "", 0, 0, 1.0, 3, 3, 3, 3, 3, 3);
        CharacterSettings cs = CharacterSettings.defaults();
        for (MapSettings ms : mMaps) {
            for (int nSeed = 1; nSeed <= 10; nSeed++) {
                TerrainMask m = TerrainGenerator.generate(W, H, nSeed, ms);
                PhysicsEvents ev = new PhysicsEvents();
                World w = TerrainCollisionTest.world(m, PhysicsSettings.defaults(), ev);
                w.registerSystem(new CharacterStateSystem(cs, ev, () -> null, new RiseRules(AnimationLibrary.load(Settings.ANIMATIONS_DIR))));
                List<Spot> mSpots = plan(m, SpawnMode.RANDOM, nSeed);
                LogTest.assertEquals(8, mSpots.size(), "posti");
                List<Entity> mAll = new ArrayList<>();
                for (Spot s : mSpots) mAll.add(Bodies.character(w, s.x(), s.y(), mSheet, s.team(), cs));
                TerrainCollisionTest.run(w, 3, null);
                for (int i = 0; i < 8; i++) {
                    LogTest.assertTrue(w.isAlive(mAll.get(i)), "vivo, seed " + nSeed);
                    LogTest.assertEquals(State.GROUNDED, w.getComponent(mAll.get(i), CharacterComponent.class).state, "a terra, seed " + nSeed);
                    var vPos = w.getComponent(mAll.get(i), TransformComponent.class).vPosition;
                    LogTest.assertTrue(vPos.getY() < WATER_Y, "fuori dall'acqua, seed " + nSeed);
                    LogTest.assertTrue(Math.abs(vPos.getX() - mSpots.get(i).x()) < R, "resta dove e' caduto, seed " + nSeed);
                }
            }
        }
    }

    private static void assertGrouped(List<Spot> l) {
        double fLeft = l.stream().filter(s -> s.team() == 0).mapToDouble(Spot::x).max().orElseThrow();
        double fRight = l.stream().filter(s -> s.team() == 1).mapToDouble(Spot::x).min().orElseThrow();
        LogTest.assertTrue(fLeft < fRight, "squadre separate: " + fLeft + " " + fRight);
    }

    private static void testGrouped() {
        MapSettings ms = defaults();
        for (int nSeed = 1; nSeed <= 20; nSeed++) {
            List<Spot> l = plan(TerrainGenerator.generate(W, H, nSeed, ms), SpawnMode.GROUPED, nSeed);
            LogTest.assertEquals(8, l.size(), "posti");
            LogTest.assertTrue(minGap(l) >= 120, "distanza");
            assertGrouped(l);
        }
    }

    private static void testCrowdedMap() {
        List<Spot> l = plan(island(200), SpawnMode.RANDOM, 1);
        LogTest.assertEquals(8, l.size(), "isola da 200 px");
        LogTest.assertTrue(minGap(l) >= 2 * R && minGap(l) < 120, "piu' vicini: " + minGap(l));
        long nStart = System.nanoTime();
        LogTest.assertTrue(plan(island(30), SpawnMode.RANDOM, 1).size() < 8, "isola da 30 px");
        LogTest.assertTrue(plan(island(100), SpawnMode.RANDOM, 1).size() < 8, "isola da 100 px");
        LogTest.assertTrue(System.nanoTime() - nStart < 2_000_000_000L, "meno di 1 s a mappa");
    }

    private static void testCrowdedGrouped() {
        for (int nWidth : new int[]{200, 150}) {
            List<Spot> l = plan(island(nWidth), SpawnMode.GROUPED, 1);
            long nFirst = l.stream().filter(s -> s.team() == 0).count();
            LogTest.assertTrue(l.size() >= 5 && Math.abs(2 * nFirst - l.size()) <= 1, "squadre pari: " + nFirst + " su " + l.size());
            assertGrouped(l);
        }
    }

    private static void testNoLand() {
        LogTest.assertTrue(plan(new TerrainMask(W, H), SpawnMode.RANDOM, 1).isEmpty(), "tutta acqua");
        LogTest.assertTrue(plan(new TerrainMask(W, H), SpawnMode.GROUPED, 1).isEmpty(), "tutta acqua, squadre separate");
    }

    private static void testSameSeed() {
        TerrainMask m = TerrainGenerator.generate(W, H, 5, defaults());
        LogTest.assertEquals(plan(m, SpawnMode.RANDOM, 9), plan(m, SpawnMode.RANDOM, 9), "stesso seed, stessi posti");
        LogTest.assertTrue(!plan(m, SpawnMode.RANDOM, 9).equals(plan(m, SpawnMode.RANDOM, 10)), "seed diverso, posti diversi");
    }

    /** Fascia centrale: cadono tutti nel mezzo; se non ci stanno la fascia si allarga. */
    private static void testCentralArea() {
        MapSettings ms = defaults();
        for (int nSeed = 1; nSeed <= 20; nSeed++) {
            TerrainMask m = TerrainGenerator.generate(W, H, nSeed, ms);
            List<Spot> l = SpawnPlanner.plan(m, WATER_Y, SpawnMode.RANDOM, 4, 120, 0.35, R, new Random(nSeed));
            LogTest.assertEquals(8, l.size(), "posti in fascia, seed " + nSeed);
            LogTest.assertTrue(minGap(l) >= 120, "distanza in fascia, seed " + nSeed);
            for (Spot s : l) LogTest.assertTrue(Math.abs(s.x() - W / 2.0) <= W * 0.75 / 2.0, "vicino al centro, seed " + nSeed + ": " + s.x());
        }
        // Fascia da 200 px al centro: 8 personaggi a 120 px non ci stanno, si allarga e restano distanti.
        List<Spot> l = SpawnPlanner.plan(TerrainGenerator.generate(W, H, 3, ms), WATER_Y, SpawnMode.RANDOM, 4, 120, 0.05, R, new Random(3));
        LogTest.assertEquals(8, l.size(), "fascia stretta allargata");
        LogTest.assertTrue(minGap(l) >= 120, "fascia stretta: distanza piena");
    }
}
