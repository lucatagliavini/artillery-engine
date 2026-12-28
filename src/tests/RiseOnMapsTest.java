package tests;

import animation.AnimationLibrary;
import core.Settings;
import core.config.CharacterSettings;
import core.config.CharacterSettings.SpawnMode;
import core.config.CharacterSheet;
import core.config.ConfigLoader;
import core.config.ExplosionSettings;
import core.config.MapSettings;
import core.config.PhysicsSettings;
import core.log.Log;
import core.log.LogLevel;
import ecs.Entity;
import ecs.World;
import ecs.components.CharacterComponent;
import ecs.components.CharacterComponent.State;
import ecs.components.TransformComponent;
import ecs.systems.ExplosionSystem;
import ecs.systems.PhysicsEvents;
import game.Bodies;
import game.character.CharacterStateSystem;
import game.character.RiseRules;
import game.team.SpawnPlanner;
import game.team.SpawnPlanner.Spot;
import graphics.puppet.CharacterRenderSystem;
import graphics.puppet.Puppet;
import graphics.puppet.Puppet.Placed;
import graphics.puppet.PuppetParts;
import graphics.puppet.PuppetParts.Part;
import graphics.puppet.RiseLayout;
import math.Vector2D;
import terrain.TerrainGenerator;
import terrain.TerrainMask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Rialzi sul terreno vero: mappe generate, esplosioni e crateri. I pendii dritti di PuppetTest non hanno bordi, gradini
 * e conche, dove una parte del corpo puo' incontrare il terreno all'improvviso.
 */
public class RiseOnMapsTest {

    private static final int W = 3840, H = 1080, SEEDS = 12, BLASTS = 6;
    private static final double DT = 1 / 120.0, R = 11, WATER_Y = 900;
    /** Spostamento massimo del bacino in uno step, e sua quota massima sopra i piedi, che in piedi e' 32 (px); lo scattante si stacca da terra. */
    private static final double MAX_STEP = 8, MAX_HEIGHT = 44, JUMP = 8;
    /** Errori trovati: si contano tutti, uno solo direbbe poco. */
    private static final List<String> WRONG = new ArrayList<>();
    private static final List<String> RISES = List.of("rialzo_fatica", "rialzo_scattante", "rialzo_comico");


    public static void runAllTests() {
        try {
            Settings.load(Settings.DEFAULT_CONFIG_DIR, null);
            Log.configure(LogLevel.OFF, Map.of(), null);
            testLedge();
            testHipsMoveSmoothly();
        } finally {
            Settings.resetForTests();
            Log.configure(LogLevel.INFO, Map.of(), null);
        }
        System.out.println("TUTTI I TEST RISEONMAPS PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    /** Un gradino basso davanti a chi e' disteso, a varie distanze: nessuno scatto. */
    private static void testLedge() {
        for (String mId : RISES) {
            for (int nHeight : new int[] {10, 25, 60, 75}) {
                for (int nGap : new int[] {-30, -12, 12, 20, 30, 45}) {
                    TerrainMask m = new TerrainMask(400, 400);
                    TerrainCollisionTest.fill(m, 0, 200, 400, 400, TerrainMask.DIRT);
                    TerrainCollisionTest.fill(m, nGap > 0 ? 200 + nGap : 0, 200 - nHeight, nGap > 0 ? 400 : 200 + nGap, 200, TerrainMask.DIRT);
                    CharacterComponent c = new CharacterComponent(sheet(), 0);
                    c.enter(State.GROUNDED);
                    c.mRise = Settings.animations().get(mId);
                    c.bRising = true;
                    double[] mLast = null;
                    int nSteps = (int) (c.mRise.duration() / DT);
                    for (int i = 0; i < nSteps; i++) {
                        c.fRise = (double) i / nSteps;
                        double[] mNow = hips(m, c, 200, 200);
                        String mWhere = mId + ", gradino di " + nHeight + " px a " + nGap + ", a " + c.fRise;
                        if (mLast != null) check(mLast, mNow, mWhere);
                        mLast = mNow;
                    }
                }
            }
        }
        noneWrong();
    }

    private static void testHipsMoveSmoothly() {
        MapSettings ms = MapSettings.from(ConfigLoader.load(Settings.DEFAULT_CONFIG_DIR.resolve("map.properties")));
        CharacterSettings cs = CharacterSettings.defaults();
        int nRises = 0;
        for (int nSeed = 1; nSeed <= SEEDS; nSeed++) {
            TerrainMask m = TerrainGenerator.generate(W, H, nSeed, ms);
            PhysicsEvents ev = new PhysicsEvents();
            World w = TerrainCollisionTest.world(m, PhysicsSettings.defaults(), ev);
            ExplosionSettings d = ExplosionSettings.defaults();
            ExplosionSystem x = new ExplosionSystem(m, new ExplosionSettings(d.push(), d.blastFactor(), d.lift(), d.maxSpeed(), 0,
                    d.shake(), d.hitStop(), d.smolderPoints(), d.smolderTime()), new Random(7), () -> 0, (e, n) -> { }, ev);
            w.registerSystem(x);
            RiseRules r = new RiseRules(AnimationLibrary.load(Settings.ANIMATIONS_DIR));
            w.registerSystem(new CharacterStateSystem(cs, ev, () -> null, r));
            List<Entity> mAll = new ArrayList<>();
            for (Spot s : SpawnPlanner.plan(m, WATER_Y, SpawnMode.RANDOM, 4, 120, 0.35, R, new Random(nSeed)))
                mAll.add(Bodies.character(w, s.x(), s.y(), sheet(), s.team(), cs));
            TerrainCollisionTest.run(w, 3, null);
            Random mRandom = new Random(nSeed);
            for (int b = 0; b < BLASTS; b++) {
                r.force(RISES.get((nSeed + b) % RISES.size()));
                for (Entity e : mAll) {
                    if (!w.isAlive(e)) continue;
                    Vector2D v = w.getComponent(e, TransformComponent.class).vPosition;
                    x.explode(v.getX() + (mRandom.nextBoolean() ? 1 : -1) * (15 + 20 * mRandom.nextDouble()), v.getY() + 5, 40, d.push());
                }
                Map<Entity, double[]> mLast = new HashMap<>();
                for (int i = 0; i < 6 / DT; i++) {
                    w.update(DT);
                    for (Entity e : mAll) {
                        CharacterComponent c = w.isAlive(e) ? w.getComponent(e, CharacterComponent.class) : null;
                        if (c == null || !c.bRising || c.state != State.GROUNDED) {
                            if (mLast.remove(e) != null) nRises++;
                            continue;
                        }
                        Vector2D v = w.getComponent(e, TransformComponent.class).vPosition;
                        double[] mNow = hips(m, c, v.getX(), v.getY() + R), mOld = mLast.put(e, mNow);
                        if (mOld != null) check(mOld, mNow, "seed " + nSeed + ", (" + (int) v.getX() + ", " + (int) v.getY() + "), " + c.mRise.id() + " a " + c.fRise);
                    }
                }
            }
        }
        LogTest.assertTrue(nRises > 200, "rialzi provati: " + nRises);
        noneWrong();
    }

    private static void noneWrong() {
        List<String> l = List.copyOf(WRONG);
        WRONG.clear();
        LogTest.assertTrue(l.isEmpty(), l.size() + " errori: " + String.join("\n", l.subList(0, Math.min(12, l.size()))));
    }

    private static CharacterSheet sheet() {
        return new CharacterSheet("t", "Test", "", "", "", 0, 0, 1.0, 3, 3, 3, 3, 3, 3);
    }

    /** Bacino rispetto ai piedi (px), disegnato come in partita. */
    private static double[] hips(TerrainMask m, CharacterComponent c, double x, double fFeet) {
        double fHeight = CharacterSettings.defaults().height(), k = fHeight / PuppetParts.FIGURE_HEIGHT;
        Puppet.Ground mNear = u -> CharacterRenderSystem.groundOffset(m, x + u * k * c.nFacing, fFeet) / k;
        for (Placed p : RiseLayout.layout(c, false, 1, mNear, CharacterRenderSystem.riseGround(m, x, fFeet, fHeight, c.nFacing)))
            if (p.part() == Part.TORSO) return new double[] {p.x() * k * c.nFacing, p.y() * k, c.nFacing};
        throw new AssertionError("busto assente");
    }

    private static void check(double[] a, double[] b, String mWhere) {
        double fStep = Math.hypot(b[0] - a[0], b[1] - a[1]);
        // Nello step in cui si volta la figura si specchia.
        if (a[2] == b[2] && fStep > MAX_STEP) WRONG.add("il bacino scatta di " + fStep + " px: " + mWhere);
        if (-b[1] > MAX_HEIGHT + (mWhere.contains("scattante") ? JUMP : 0)) WRONG.add("il bacino sale a " + -b[1] + " px: " + mWhere);
    }
}
