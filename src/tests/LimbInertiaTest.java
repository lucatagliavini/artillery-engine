package tests;

import animation.Channel;
import core.Settings;
import core.config.CharacterSettings;
import core.config.CharacterSheet;
import core.config.ExplosionSettings;
import core.config.PhysicsSettings;
import core.log.Log;
import core.log.LogLevel;
import ecs.Entity;
import ecs.World;
import ecs.components.CharacterComponent;
import ecs.components.CharacterComponent.State;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;
import ecs.systems.ExplosionSystem;
import ecs.systems.PhysicsEvents;
import game.Bodies;
import game.character.CharacterStateSystem;
import game.character.LimbInertia;
import game.character.RiseRules;
import graphics.puppet.Puppet;
import graphics.puppet.Puppet.Placed;
import graphics.puppet.PuppetParts.Part;
import graphics.puppet.PuppetPose;
import graphics.puppet.RiseLayout;
import math.Vector2D;
import terrain.TerrainMask;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Braccia e gambe di chi e' sbalzato: niente scatti, niente nuoto, giunture nei limiti, fermi quando e' disteso. */
public class LimbInertiaTest {

    private static final int W = 2400, H = 900, FLOOR = 700;
    private static final double DT = 1 / 120.0, R = 11, HEIGHT = 80;
    /** Spostamento massimo di un angolo in uno step (gradi): poco piu' della velocita' massima, 1400 gradi/s. */
    private static final double MAX_STEP = 12;
    private static final List<Channel> BENDS = List.of(Channel.gomito_vicino, Channel.gomito_lontano, Channel.ginocchio_vicino, Channel.ginocchio_lontano);

    public static void runAllTests() {
        try {
            Settings.load(Settings.DEFAULT_CONFIG_DIR, null);
            Log.configure(LogLevel.OFF, Map.of(), null);
            testNoSnap();
            testNoSwimming();
            testStillWhenLying();
            testHandsAboveGround();
            testRollKeepsHandsAndFeet();
            testRepeatable();
        } finally {
            Settings.resetForTests();
            Log.configure(LogLevel.INFO, Map.of(), null);
        }
        System.out.println("TUTTI I TEST LIMBINERTIA PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static final class Scene {
        final TerrainMask m = new TerrainMask(W, H);
        final World w;
        final ExplosionSystem x;
        final RiseRules r = new RiseRules(Settings.animations());
        final Entity e;
        final CharacterComponent c;
        double fTime = 0;

        Scene() {
            TerrainCollisionTest.fill(this.m, 0, FLOOR, W, H, TerrainMask.DIRT);
            PhysicsEvents ev = new PhysicsEvents();
            this.w = TerrainCollisionTest.world(this.m, PhysicsSettings.defaults(), ev);
            ExplosionSettings d = ExplosionSettings.defaults();
            this.x = new ExplosionSystem(this.m, new ExplosionSettings(d.push(), d.blastFactor(), d.lift(), d.maxSpeed(), 0, d.shake(), d.hitStop(),
                    d.smolderPoints(), d.smolderTime()), new Random(7), () -> 0, (e, n) -> { }, ev);
            this.w.registerSystem(this.x);
            this.w.registerSystem(new CharacterStateSystem(CharacterSettings.defaults(), ev, () -> null, this.r));
            this.e = Bodies.character(this.w, 1200, FLOOR - R - 5, new CharacterSheet("t", "Test", "", "", "", 0, 0, 1.0, 3, 3, 3, 3, 3, 3), 0,
                    CharacterSettings.defaults());
            this.c = this.w.getComponent(this.e, CharacterComponent.class);
            for (int i = 0; i < 60; i++) this.step();
        }

        /** Uno step e il disegno, che ricorda gli angoli mostrati. Li restituisce. */
        double[] step() {
            // Il tempo nello stato in partita lo conta CharacterControllerSystem.
            this.c.fStateTime += DT;
            this.w.update(DT);
            this.fTime += DT;
            this.draw();
            return this.c.mShown.clone();
        }

        List<Placed> draw() {
            if (this.c.bRising) return RiseLayout.layout(this.c, false, this.fTime, x -> 0, x -> 0);
            Vector2D v = this.w.getComponent(this.e, VelocityComponent.class).vVelocity;
            PuppetPose p = PuppetPose.of(this.c, false, v.getX(), v.getY(), this.fTime, HEIGHT);
            this.c.mShown = new double[] {p.lean(), p.head(), p.nearArm(), p.nearElbow(), p.farArm(), p.farElbow(), p.nearThigh(), p.nearKnee(),
                    p.farThigh(), p.farKnee(), p.breath()};
            return Puppet.layout(p, 1);
        }

        void explode(int nSide, double fPush) {
            Vector2D v = this.w.getComponent(this.e, TransformComponent.class).vPosition;
            this.x.explode(v.getX() - 25 * nSide, v.getY() + 6, 30, ExplosionSettings.defaults().push() * fPush);
        }
    }

    /** Segue un volo intero dal colpo, controllando ogni step. */
    private static void follow(Scene s, String mWhere) {
        double[] mLast = s.c.mShown.clone();
        int nFacing = s.c.nFacing;
        for (int i = 0; i < 1500 && (i == 0 || s.c.state == State.BLOWN); i++) {
            double[] mNow = s.step();
            for (Channel h : Channel.values()) {
                int k = h.ordinal();
                if (BENDS.contains(h)) LogTest.assertTrue(mNow[k] >= 0 && mNow[k] <= LimbInertia.MAX_BEND, h + " a " + mNow[k] + ": " + mWhere);
                if (h == Channel.respiro || nFacing != s.c.nFacing) continue;
                double f = Math.abs(Math.IEEEremainder(mNow[k] - mLast[k], 360));
                LogTest.assertTrue(f < MAX_STEP, h + " scatta di " + f + " gradi: " + mWhere + ", step " + i);
            }
            mLast = mNow;
            nFacing = s.c.nFacing;
        }
        LogTest.assertEquals(State.GROUNDED, s.c.state, "a terra: " + mWhere);
    }

    /** Colpito da fermo, in cammino, in volo e a meta' di ogni rialzo, da entrambi i lati, piano e forte. */
    private static void testNoSnap() {
        for (int nSide : new int[] {1, -1}) {
            for (double fPush : new double[] {0.4, 1}) {
                String mWhere = ", lato " + nSide + ", spinta " + fPush;
                Scene s = new Scene();
                s.explode(nSide, fPush);
                follow(s, "da fermo" + mWhere);

                s = new Scene();
                s.c.bWalking = true;
                s.c.fWalked = 30;
                s.draw();
                s.explode(nSide, fPush);
                follow(s, "in cammino" + mWhere);

                s = new Scene();
                s.explode(1, fPush);
                for (int i = 0; i < 25; i++) s.step();
                s.explode(nSide, fPush);
                follow(s, "in volo" + mWhere);

                for (String mId : List.of("rialzo_fatica", "rialzo_scattante", "rialzo_comico")) {
                    for (double fAt : new double[] {0.05, 0.3, 0.6, 0.9}) {
                        s = new Scene();
                        s.r.force(mId);
                        s.explode(1, 0.5);
                        s.step();
                        for (int i = 0; i < 2000 && !(s.c.bRising && s.c.fRise >= fAt); i++) s.step();
                        LogTest.assertTrue(s.c.bRising, "si rialza");
                        s.explode(nSide, fPush);
                        follow(s, mId + " a " + fAt + mWhere);
                    }
                }
            }
        }
    }

    /** In un volo lungo le braccia non fanno avanti e indietro: poche inversioni, e sempre piu' piccole. */
    private static void testNoSwimming() {
        for (int nFacing : new int[] {1, -1}) {
            Scene s = new Scene();
            s.c.nFacing = nFacing;
            s.explode(1, 1);
            s.step();
            int nTurns = 0, nDir = 0, nSteps = 0;
            double fFrom = s.c.mLimbs[Channel.braccio_vicino.ordinal()];
            while (!s.c.bTouched && nSteps < 1000) {
                s.step();
                nSteps++;
                double a = s.c.mLimbs[Channel.braccio_vicino.ordinal()];
                // Conta solo i movimenti che si vedono: almeno 12 gradi.
                if (Math.abs(a - fFrom) < 12) continue;
                int n = a > fFrom ? 1 : -1;
                if (nDir != 0 && n != nDir) nTurns++;
                nDir = n;
                fFrom = a;
            }
            LogTest.assertTrue(nSteps > 60, "volo abbastanza lungo: " + nSteps);
            LogTest.assertTrue(nTurns <= 4, "inversioni del braccio in " + nSteps + " step: " + nTurns);
        }
    }

    /** Disteso da mezzo secondo gli arti sono fermi sulla posa. */
    private static void testStillWhenLying() {
        Scene s = new Scene();
        s.explode(1, 1);
        int nLying = 0;
        while (nLying < 60) {
            s.step();
            nLying = s.c.fLying >= 1 && s.c.state == State.BLOWN ? nLying + 1 : 0;
            if (!s.c.bRising) continue;
            // Si e' fermato prima: gli arti che ha basta che siano vicini a "disteso".
            break;
        }
        double[] v = s.c.mLimbs;
        LogTest.assertTrue(Math.abs(v[Channel.braccio_vicino.ordinal()] - 142) < 25, "braccio disteso: " + v[Channel.braccio_vicino.ordinal()]);
        LogTest.assertTrue(Math.abs(v[Channel.ginocchio_vicino.ordinal()] - 10) < 20, "gamba distesa: " + v[Channel.ginocchio_vicino.ordinal()]);
    }

/** Steso da 0,3 s, anche tra un rimbalzo e l'altro, le mani non affondano: al massimo 8 px (unita' dello scheletro, 13 = 1 px). */
private static void testHandsAboveGround() {
    for (int nFacing : new int[] {1, -1}) {
        for (double fPush : new double[] {0.4, 1}) {
            Scene s = new Scene();
            s.c.nFacing = nFacing;
            s.explode(1, fPush);
            s.step();
            int nLying = 0;
            for (int i = 0; i < 1500 && s.c.state == State.BLOWN; i++) {
                s.step();
                nLying = s.c.bTouched && !s.c.bBackward ? nLying + 1 : 0;
                if (nLying < 36) continue;
                double[][] m = tips(s.draw(), s.c.nFacing);
                double fDeep = Math.max(m[0][1], m[1][1]);
                LogTest.assertTrue(fDeep < 105, "mano a " + fDeep + " sotto i piedi, verso " + nFacing + ", spinta " + fPush);
            }
        }
    }
}

/** Quando rotola sul fianco testa, pugni e piedi restano vicini a dov'erano a schermo (unita' dello scheletro, 13 = 1 px). */
    private static void testRollKeepsHandsAndFeet() {
        Scene s = new Scene();
        s.c.nFacing = -1;
        s.explode(1, 0.6);
        s.step();
        LogTest.assertTrue(s.c.bBackward, "colpito di fronte");
        int nRolls = 0;
        double[][] mLast = null;
        for (int i = 0; i < 1500 && s.c.state == State.BLOWN; i++) {
            int nFacing = s.c.nFacing;
            s.step();
            double[][] mNow = tips(s.draw(), s.c.nFacing);
            if (nFacing != s.c.nFacing) {
                nRolls++;
                // Vicino e lontano si scambiano.
                double fHands = Math.max(far(mLast[0], mNow[1]), far(mLast[1], mNow[0])), fFeet = Math.max(far(mLast[2], mNow[3]), far(mLast[3], mNow[2]));
                LogTest.assertTrue(fHands < 160, "mani spostate di " + fHands);
                LogTest.assertTrue(fFeet < 200, "piedi spostati di " + fFeet);
                LogTest.assertTrue(far(mLast[4], mNow[4]) < 120, "testa spostata di " + far(mLast[4], mNow[4]));
            }
            mLast = mNow;
        }
        LogTest.assertEquals(1, nRolls, "rotola una volta");
    }

    /** Pugno vicino e lontano, caviglia vicina e lontana, testa: a schermo. */
    private static double[][] tips(List<Placed> l, int nFacing) {
        double[][] m = new double[5][];
        for (Placed p : l) {
            int i = p.part() == Part.FOREARM ? (p.far() ? 1 : 0) : p.part() == Part.SHIN ? (p.far() ? 3 : 2) : p.part() == Part.HEAD ? 4 : -1;
            if (i < 0) continue;
            double fLong = i == 4 ? -130 : 187, c = Math.cos(p.angle()), s = Math.sin(p.angle());
            m[i] = new double[] {(p.x() - fLong * s) * nFacing, p.y() + fLong * c};
        }
        return m;
    }

    private static double far(double[] a, double[] b) {
        return Math.hypot(a[0] - b[0], a[1] - b[1]);
    }

    private static void testRepeatable() {
        double[][] m = new double[2][];
        for (int k = 0; k < 2; k++) {
            Scene s = new Scene();
            s.explode(1, 0.8);
            for (int i = 0; i < 90; i++) s.step();
            m[k] = s.c.mLimbs.clone();
        }
        LogTest.assertTrue(Arrays.equals(m[0], m[1]), "stesso colpo, stesso movimento");
    }
}
