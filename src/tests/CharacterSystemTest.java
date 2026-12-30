package tests;

import animation.AnimationLibrary;
import core.Settings;
import ecs.components.HitKind;
import game.character.RiseRules;
import core.config.CharacterSettings;
import core.config.CharacterSheet;
import core.config.ExplosionSettings;
import core.config.PhysicsSettings;
import core.log.Log;
import core.log.LogLevel;
import ecs.Entity;
import ecs.World;
import ecs.components.BounceComponent;
import ecs.components.CharacterComponent;
import ecs.components.CharacterComponent.State;
import ecs.components.SleepComponent;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;
import ecs.systems.ExplosionSystem;
import ecs.systems.LifetimeSystem;
import ecs.systems.MotionSystem;
import ecs.systems.PhysicsEvents;
import ecs.systems.PhysicsQueries;
import ecs.systems.TerrainCollisionSystem;
import game.Bodies;
import game.character.CharacterCommand;
import game.character.CharacterControllerSystem;
import game.character.CharacterStateSystem;
import math.Vector2D;
import terrain.TerrainMask;

import java.util.Arrays;
import java.util.Map;
import java.util.Random;

/** Test headless dei personaggi: cammino, salto, mira, volo e atterraggio coi sistemi veri. */
public class CharacterSystemTest {

    private static final double DT = TerrainCollisionTest.DT;
    private static final double R = Bodies.CHARACTER_RADIUS;
    private static final double PUSH = 2800.0;
    private static final int W = 1200, H = 600, FLOOR = 400;
    private static final CharacterSettings SETTINGS = CharacterSettings.defaults();
    private static final RiseRules RISES = new RiseRules(AnimationLibrary.load(Settings.ANIMATIONS_DIR));
    private static final double AIM = CharacterControllerSystem.aimHeight(SETTINGS);

    public static void runAllTests() {
        Log.configure(LogLevel.OFF, Map.of(), null);
        testLandsAndStands();
        testWalkSpeed();
        testJumpOverWall();
        testCrouch();
        testAimAngle();
        testFacing();
        testWalksOffCliff();
        testFallsWhenGroundRemoved();
        testBlownWhileWalking();
        testTumble();
        testFlightDirection();
        testRollKeepsSilhouette();
        testVerticalPush();
        testLastPushDecides();
        testHitWhileRising();
        testGroundLostWhileRising();
        testLiesAlongSlope();
        testLooksAtShooter();
        testBlownOnLandingStep();
        testBulk();
        testWeakPush();
        testWeakPushOnFastFall();
        Log.configure(LogLevel.INFO, Map.of(), null);
        System.out.println("TUTTI I TEST CHARACTERSYSTEM PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static CharacterSheet sheet(int nPace, int nSteady, int nBulk) {
        return new CharacterSheet("t", "Test", "", "", "", 0, 0xFFFDB27F, 1.0, 3, nPace, 3, nSteady, 3, nBulk);
    }

    private static CharacterCommand walk(int nDir) {
        return new CharacterCommand(nDir, false, false, Double.NaN, Double.NaN);
    }

    private static CharacterCommand aim(double x, double y, boolean bCrouch) {
        return new CharacterCommand(0, false, bCrouch, x, y);
    }

    /** Pianura con tutti i sistemi; il comando vale per tutti i personaggi e si cambia durante il test. */
    private static final class Scene {
        final TerrainMask m = new TerrainMask(W, H);
        final World w = new World();
        final PhysicsEvents ev = new PhysicsEvents();
        final ExplosionSystem x;
        /** Da eseguire durante lo step, al posto di un'arma. */
        Runnable mPush = null;
        CharacterCommand mCommand = CharacterCommand.NONE;
        /** Chi spara, per CharacterStateSystem. */
        Entity mShooter = null;

        Scene() {
            TerrainCollisionTest.fill(this.m, 0, FLOOR, W, H, TerrainMask.DIRT);
            PhysicsSettings ps = PhysicsSettings.defaults();
            ExplosionSettings d = ExplosionSettings.defaults();
            this.x = new ExplosionSystem(this.m, new ExplosionSettings(d.push(), d.blastFactor(), d.lift(), d.maxSpeed(), 0,
                    d.shake(), d.hitStop(), d.smolderPoints(), d.smolderTime()), new Random(7), () -> 0, (e, n) -> { }, ev);
            this.w.registerSystem(ev);
            this.w.registerSystem(new CharacterControllerSystem(this.m, SETTINGS, e -> this.command()));
            this.w.registerSystem(new MotionSystem(ps, () -> 0.0));
            this.w.registerSystem(new TerrainCollisionSystem(this.m, ps, ev));
            this.w.registerSystem(this.x);
            this.w.registerSystem(new CharacterStateSystem(SETTINGS, ev, () -> this.mShooter, RISES));
            this.w.registerSystem(new LifetimeSystem());
        }

        private CharacterCommand command() {
            if (this.mPush != null) this.mPush.run();
            return this.mCommand;
        }

        /** Personaggio gia' a terra in x. */
        Entity standing(double x, CharacterSheet mSheet) {
            Entity e = Bodies.character(this.w, x, FLOOR - R - 5, mSheet, 0, SETTINGS);
            this.run(0.5);
            LogTest.assertEquals(State.GROUNDED, this.ch(e).state, "a terra all'inizio");
            return e;
        }

        Entity standing(double x) {
            return this.standing(x, sheet(3, 3, 3));
        }

        void run(double fSeconds) {
            TerrainCollisionTest.run(this.w, fSeconds, null);
        }

        /** Avanza finche' e' a terra; fallisce oltre fMax secondi. */
        void untilGrounded(Entity e, double fMax) {
            for (double t = 0; t < fMax; t += DT) {
                this.w.update(DT);
                if (this.ch(e).state == State.GROUNDED) return;
            }
            LogTest.assertTrue(false, "a terra entro " + fMax + " s, stato " + this.ch(e).state);
        }

        /** Personaggio fatto volare via e a meta' del rialzo. */
        Entity rising(double x) {
            Entity e = this.standing(x);
            this.x.explode(this.pos(e).getX() - 25, FLOOR - 5, 40, PUSH);
            this.w.update(DT);
            this.untilGrounded(e, 15);
            while (this.ch(e).bRising && this.ch(e).fRise < 0.3) this.w.update(DT);
            LogTest.assertTrue(this.ch(e).bRising, "si sta rialzando");
            return e;
        }

        /** Spinta verso destra durante lo step, come da un'arma. */
        void pushAfterClear(Entity e, double fSpeed, HitKind k) {
            this.mPush = () -> this.ev.push(this.w, e, fSpeed, 0, 0, FLOOR, 900, k);
            this.w.update(DT);
            this.mPush = null;
        }

        CharacterComponent ch(Entity e) {
            return this.w.getComponent(e, CharacterComponent.class);
        }

        Vector2D pos(Entity e) {
            return this.w.getComponent(e, TransformComponent.class).vPosition;
        }

        Vector2D vel(Entity e) {
            return this.w.getComponent(e, VelocityComponent.class).vVelocity;
        }
    }

    private static void near(double fExpected, double fActual, double fTolerance, String mWhat) {
        TerrainCollisionTest.near(fExpected, fActual, fTolerance, mWhat);
    }

    private static void testLandsAndStands() {
        Scene s = new Scene();
        Entity e = Bodies.character(s.w, 300, FLOOR - R - 100, sheet(3, 3, 3), 1, SETTINGS);
        LogTest.assertEquals(State.AIRBORNE, s.ch(e).state, "nasce in aria");
        LogTest.assertEquals(1, s.ch(e).nTeam, "squadra");
        s.untilGrounded(e, 1.0);
        double x = s.pos(e).getX(), y = s.pos(e).getY();
        near(FLOOR - R, y, 0.1, "appoggiato");
        TerrainCollisionTest.run(s.w, 2, () -> {
            LogTest.assertTrue(s.pos(e).getX() == x && s.pos(e).getY() == y, "posizione identica");
            LogTest.assertEquals(State.GROUNDED, s.ch(e).state, "resta a terra");
        });
        LogTest.assertTrue(PhysicsQueries.isSettled(s.w), "assestato");
    }

    private static void testWalkSpeed() {
        for (int[] c : new int[][]{{3, 70}, {5, 91}}) {
            Scene s = new Scene();
            Entity e = s.standing(300, sheet(c[0], 3, 3));
            double x = s.pos(e).getX();
            s.mCommand = walk(1);
            s.run(1);
            near(c[1], s.pos(e).getX() - x, 2, "strada in 1 s con passo " + c[0]);
            near(s.pos(e).getX() - x, s.ch(e).fWalked, 0.01, "strada contata");
            LogTest.assertTrue(s.ch(e).bWalking, "cammina");
            s.mCommand = CharacterCommand.NONE;
            s.run(DT);
            LogTest.assertTrue(!s.ch(e).bWalking, "fermo");
        }
    }

    private static void testJumpOverWall() {
        Scene s = new Scene();
        TerrainCollisionTest.fill(s.m, 340, FLOOR - 40, 350, FLOOR, TerrainMask.DIRT);
        Entity mWalker = s.standing(300);
        s.mCommand = walk(1);
        s.run(3);
        LogTest.assertTrue(s.pos(mWalker).getX() < 340, "camminando resta bloccato: x " + s.pos(mWalker).getX());

        Scene t = new Scene();
        TerrainCollisionTest.fill(t.m, 340, FLOOR - 40, 350, FLOOR, TerrainMask.DIRT);
        Entity e = t.standing(300);
        t.mCommand = new CharacterCommand(0, true, false, Double.NaN, Double.NaN);
        t.w.update(DT);
        LogTest.assertEquals(State.GROUNDED, t.ch(e).state, "prima si accuccia");
        LogTest.assertTrue(t.ch(e).fWindup > 0, "caricamento iniziato");
        t.mCommand = CharacterCommand.NONE;
        t.run(SETTINGS.jumpWindup());
        LogTest.assertEquals(State.AIRBORNE, t.ch(e).state, "in aria");
        t.untilGrounded(e, 2);
        LogTest.assertTrue(t.pos(e).getX() > 350 + R, "oltre il muro: x " + t.pos(e).getX());
        near(FLOOR - R, t.pos(e).getY(), 0.1, "di nuovo a terra");
    }

    /** Meta' dell'escursione della mira in un periodo (gradi). */
    private static double swayOf(Scene s, Entity e) {
        double[] m = {1e9, -1e9};
        TerrainCollisionTest.run(s.w, SETTINGS.swayPeriod(), () -> {
            double f = Math.toDegrees(s.ch(e).fAim);
            m[0] = Math.min(m[0], f);
            m[1] = Math.max(m[1], f);
        });
        return (m[1] - m[0]) / 2.0;
    }

    private static void testCrouch() {
        Scene s = new Scene();
        Entity e = s.standing(300);
        double x = s.pos(e).getX();
        s.mCommand = new CharacterCommand(1, true, true, Double.NaN, Double.NaN);
        s.run(0.5);
        LogTest.assertTrue(s.pos(e).getX() == x, "abbassato non cammina");
        LogTest.assertTrue(s.ch(e).bCrouched && !s.ch(e).bWalking, "abbassato");
        LogTest.assertEquals(State.GROUNDED, s.ch(e).state, "abbassato non salta");
        s.mCommand = aim(600, s.pos(e).getY() - AIM, true);
        near(1, swayOf(s, e), 0.05, "oscillazione da abbassato");
        s.mCommand = aim(600, s.pos(e).getY() - AIM, false);
        near(4, swayOf(s, e), 0.05, "oscillazione in piedi");
        Scene t = new Scene();
        Entity mSteady = t.standing(300, sheet(3, 5, 3));
        near(4 * 0.7, swayOf(t, mSteady), 0.05, "mano ferma 5");
    }

    private static void testAimAngle() {
        Scene s = new Scene();
        Entity e = s.standing(300);
        double[][] mCases = {{100, 0, 0}, {0, -100, -90}, {-100, 100, 135}};
        for (double[] c : mCases) {
            s.mCommand = aim(s.pos(e).getX() + c[0], s.pos(e).getY() - AIM + c[1], true);
            s.w.update(DT);
            near(c[2], Math.toDegrees(s.ch(e).fAim), SETTINGS.crouchSway() + 1e-6, "mira verso " + c[2]);
        }
        s.mCommand = CharacterCommand.NONE;
        s.run(1);
        near(135, Math.toDegrees(s.ch(e).fAim), SETTINGS.sway() + 1e-6, "senza comando la mira resta");
    }

    private static void testFacing() {
        Scene s = new Scene();
        Entity e = s.standing(300);
        s.mCommand = aim(100, 300, false);
        s.w.update(DT);
        LogTest.assertEquals(-1, s.ch(e).nFacing, "guarda il cursore");
        s.mCommand = new CharacterCommand(1, false, false, 100, 300);
        s.w.update(DT);
        LogTest.assertEquals(1, s.ch(e).nFacing, "guarda dove cammina");
    }

    private static void testWalksOffCliff() {
        Scene s = new Scene();
        TerrainCollisionTest.fill(s.m, 320, FLOOR, W, FLOOR + 80, TerrainMask.EMPTY);
        Entity e = s.standing(300);
        s.mCommand = walk(1);
        int[] nChanges = {0};
        State[] mLast = {State.GROUNDED};
        TerrainCollisionTest.run(s.w, 1.5, () -> {
            if (s.ch(e).state != mLast[0]) nChanges[0]++;
            mLast[0] = s.ch(e).state;
        });
        LogTest.assertEquals(State.GROUNDED, s.ch(e).state, "atterrato sotto");
        near(FLOOR + 80 - R, s.pos(e).getY(), 0.1, "in fondo al precipizio");
        LogTest.assertEquals(2, nChanges[0], "una sola caduta, stato senza sfarfallio");
    }

    private static void testFallsWhenGroundRemoved() {
        Scene s = new Scene();
        Entity e = s.standing(300);
        double y = s.pos(e).getY();
        s.m.carveCircle(300, FLOOR + 10, 40);
        s.w.update(DT);
        LogTest.assertEquals(State.AIRBORNE, s.ch(e).state, "cade");
        s.untilGrounded(e, 2);
        LogTest.assertTrue(s.pos(e).getY() > y + 20, "piu' in basso");
    }

    private static void testBlownWhileWalking() {
        double[][] mEnd = new double[2][];
        for (int k = 0; k < 2; k++) {
            Scene s = new Scene();
            Entity e = s.standing(600);
            s.mCommand = walk(1);
            s.run(0.2);
            s.x.explode(s.pos(e).getX() + 25, FLOOR - 5, 40, PUSH);
            s.w.update(DT);
            LogTest.assertEquals(State.BLOWN, s.ch(e).state, "sbalzato");
            LogTest.assertTrue(!s.ch(e).bWalking, "non cammina in volo");
            near(SETTINGS.blownBounce(), s.w.getComponent(e, BounceComponent.class).fBounciness, 0, "rimbalza");
            // Con o senza tasto premuto il volo e' identico.
            if (k == 1) s.mCommand = CharacterCommand.NONE;
            s.run(0.2);
            mEnd[k] = new double[]{s.vel(e).getX(), s.vel(e).getY(), s.pos(e).getX()};
            s.mCommand = CharacterCommand.NONE;
            LogTest.assertTrue(s.ch(e).fTilt < -40 && s.ch(e).fTilt > -90, "sulla schiena in volo: " + s.ch(e).fTilt);
            s.untilGrounded(e, 15);
            s.run(1.5);
            near(0, s.ch(e).fTilt, 0, "di nuovo in piedi");
            near(0, s.w.getComponent(e, BounceComponent.class).fBounciness, 0, "non rimbalza piu'");
        }
        LogTest.assertTrue(Arrays.equals(mEnd[0], mEnd[1]), "i comandi non cambiano il volo");
    }

    /** Niente capriole: inclinato in volo, poi disteso sul suolo; fermo si rialza con calma e solo dopo cammina. */
    private static void testTumble() {
        Scene s = new Scene();
        Entity e = s.standing(600);
        s.x.explode(s.pos(e).getX() - 25, FLOOR - 5, 40, PUSH);
        s.w.update(DT);
        CharacterComponent c = s.ch(e);
        LogTest.assertEquals(1, c.nFacing, "guarda dove vola");
        double fMin = 0, fMax = 0, fFlight = 0;
        for (int i = 0; i < 2000 && c.state == State.BLOWN; i++) {
            s.w.update(DT);
            fMin = Math.min(fMin, c.fTilt);
            fMax = Math.max(fMax, c.fTilt);
            if (!c.bTouched) fFlight = Math.max(fFlight, c.fTilt);
        }
        LogTest.assertTrue(fFlight > 40 && fFlight < 90, "inclinato nel primo volo: " + fFlight);
        LogTest.assertTrue(fMax < 120 && fMin > -10, "non gira su se stesso: " + fMin + ".." + fMax);
        LogTest.assertTrue(c.fTilt > 60, "fermo, ancora disteso: " + c.fTilt);
        double x = s.pos(e).getX();
        s.mCommand = walk(1);
        s.run(0.05);
        near(x, s.pos(e).getX(), 0, "mentre si rialza non cammina");
        s.run(2.5);
        near(0, c.fTilt, 0, "in piedi");
        LogTest.assertTrue(s.pos(e).getX() > x, "ora cammina");
    }

/** Colpito di fronte vola sulla schiena senza voltarsi, alle spalle a testa avanti; in ogni caso finisce prono e si rialza. */
private static void testFlightDirection() {
    double[][] mEnd = new double[2][];
    for (int nSide : new int[] {1, -1}) {
        for (int nFacing : new int[] {1, -1}) {
            Scene s = new Scene();
            Entity e = s.standing(1000);
            CharacterComponent c = s.ch(e);
            c.nFacing = nFacing;
            s.x.explode(s.pos(e).getX() - 25 * nSide, FLOOR - 5, 40, PUSH * 0.6);
            s.w.update(DT);
            boolean bBackward = nFacing != nSide;
            String mWhere = "spinto a " + nSide + ", guarda a " + nFacing;
            LogTest.assertEquals(nFacing, c.nFacing, "non si volta: " + mWhere);
            LogTest.assertEquals(bBackward, c.bBackward, "all'indietro: " + mWhere);
            s.run(0.2);
            LogTest.assertTrue(bBackward ? c.fTilt < -40 && c.fTilt > -90 : c.fTilt > 40 && c.fTilt < 90, "inclinato: " + c.fTilt + ", " + mWhere);
            s.untilGrounded(e, 15);
            LogTest.assertTrue(c.fTilt > 60 && !c.bBackward, "a pancia sotto: " + c.fTilt + ", " + mWhere);
            LogTest.assertEquals(nSide, c.nFacing, "testa nel verso del volo: " + mWhere);
            if (nSide == 1) mEnd[bBackward ? 1 : 0] = new double[] {s.pos(e).getX(), s.pos(e).getY()};
            s.run(3);
            near(0, c.fTilt, 0, "in piedi: " + mWhere);
        }
    }
    LogTest.assertTrue(Arrays.equals(mEnd[0], mEnd[1]), "la traiettoria non dipende da dove guarda");
}

/** Rotolando a pancia sotto il corpo, visto di lato, non scatta; anche su un pendio. */
private static void testRollKeepsSilhouette() {
    for (int nSlope : new int[] {0, 1, -1}) {
        Scene s = new Scene();
        for (int x = 0; nSlope != 0 && x < W; x++) {
            int y = FLOOR - 200 + nSlope * (x - 700) / 2;
            TerrainCollisionTest.fill(s.m, x, Math.max(0, Math.min(FLOOR, y)), x + 1, FLOOR, TerrainMask.DIRT);
        }
        Entity e = Bodies.character(s.w, 700, (nSlope == 0 ? FLOOR : FLOOR - 200) - R - 8, sheet(3, 3, 3), 0, SETTINGS);
        s.run(0.6);
        CharacterComponent c = s.ch(e);
        c.nFacing = -1;
        s.x.explode(s.pos(e).getX() - 25, s.pos(e).getY() + 6, 30, PUSH * 0.4);
        int nRolls = 0;
        double fLast = 0;
        for (int i = 0; i < 2400 && (c.state == State.BLOWN || i == 0); i++) {
            int nBefore = c.nFacing;
            s.w.update(DT);
            double fNow = c.fTilt * c.nFacing;
            if (nBefore != c.nFacing) nRolls++;
            near(fLast, fNow, 14, "inclinazione a schermo, pendio " + nSlope + ", step " + i);
            fLast = fNow;
        }
        LogTest.assertEquals(1, nRolls, "rotola una volta sola, pendio " + nSlope);
        s.run(3);
        near(0, c.fTilt, 0, "in piedi, pendio " + nSlope);
    }
}

/** Spinta solo verso l'alto: vola nel verso in cui guarda. */
private static void testVerticalPush() {
    Scene s = new Scene();
    Entity e = s.standing(600);
    s.ch(e).nFacing = -1;
    s.mPush = () -> s.ev.push(s.w, e, 0, -300, 600, FLOOR, 900, HitKind.DIRETTO);
    s.w.update(DT);
    s.mPush = null;
    LogTest.assertEquals(State.BLOWN, s.ch(e).state, "vola");
    LogTest.assertTrue(!s.ch(e).bBackward && s.ch(e).nFacing == -1, "nel verso in cui guarda");
    s.untilGrounded(e, 10);
    s.run(3);
    near(0, s.ch(e).fTilt, 0, "in piedi");
}

/** Il modo di rialzarsi segue l'ultimo colpo che lo ha fatto volare, anche nello stesso step; una spinta debole non conta. */
    private static void testLastPushDecides() {
        for (boolean bSameStep : new boolean[] {true, false}) {
            Scene s = new Scene();
            Entity e = s.standing(600);
            if (!bSameStep) s.pushAfterClear(e, 200, HitKind.DIRETTO);
            s.x.explode(s.pos(e).getX() - 25, FLOOR - 5, 40, PUSH);
            if (bSameStep) s.pushAfterClear(e, 200, HitKind.DIRETTO);
            else s.w.update(DT);
            LogTest.assertEquals(HitKind.ESPLOSIONE, s.ch(e).hitKind, "l'ultima spinta, stesso step " + bSameStep);
        }
        Scene s = new Scene();
        Entity e = s.standing(600);
        s.pushAfterClear(e, 200, HitKind.DIRETTO);
        LogTest.assertEquals(State.BLOWN, s.ch(e).state, "vola via");
        LogTest.assertEquals(HitKind.DIRETTO, s.ch(e).hitKind, "colpo diretto");
        s.pushAfterClear(e, 20, HitKind.MISCHIA);
        LogTest.assertEquals(HitKind.DIRETTO, s.ch(e).hitKind, "una spinta debole non conta");
    }

    /** Colpito mentre si rialza: vola di nuovo, partendo dall'inclinazione che aveva. */
    private static void testHitWhileRising() {
        Scene s = new Scene();
        Entity e = s.rising(600);
        CharacterComponent c = s.ch(e);
        double fTilt = c.fTilt;
        int nFacing = c.nFacing;
        s.x.explode(s.pos(e).getX() - 25 * nFacing, FLOOR - 5, 40, PUSH);
        s.w.update(DT);
        LogTest.assertEquals(State.BLOWN, c.state, "vola di nuovo");
        LogTest.assertTrue(!c.bRising, "non si rialza piu'");
        LogTest.assertEquals(nFacing, c.nFacing, "stesso verso");
        near(fTilt, c.fTilt, 15, "riparte dall'inclinazione che aveva");
    }

    /** Il terreno sparisce mentre si rialza: cade, e alla fine e' in piedi piu' in basso. */
    private static void testGroundLostWhileRising() {
        Scene s = new Scene();
        Entity e = s.rising(600);
        double y = s.pos(e).getY();
        TerrainCollisionTest.fill(s.m, 0, FLOOR, W, FLOOR + 100, TerrainMask.EMPTY);
        s.w.getComponent(e, SleepComponent.class).bAsleep = false;
        s.run(0.1);
        LogTest.assertEquals(State.AIRBORNE, s.ch(e).state, "cade");
        s.run(3);
        LogTest.assertEquals(State.GROUNDED, s.ch(e).state, "di nuovo a terra");
        near(y + 100, s.pos(e).getY(), 1, "piu' in basso");
        LogTest.assertTrue(!s.ch(e).bRising && s.ch(e).fTilt == 0, "in piedi");
    }

    /** Rialzandosi guarda chi ha sparato (a destra, oltre dove atterra); se non c'e', l'esplosione (a sinistra). */
    private static void testLooksAtShooter() {
        for (boolean bShooter : new boolean[] {false, true}) {
            Scene s = new Scene();
            Entity e = s.standing(500);
            if (bShooter) s.mShooter = s.standing(1150);
            s.x.explode(s.pos(e).getX() - 25, FLOOR - 5, 40, PUSH * 0.6);
            s.w.update(DT);
            CharacterComponent c = s.ch(e);
            LogTest.assertEquals(1, c.nFacing, "vola guardando avanti");
            s.untilGrounded(e, 15);
            LogTest.assertTrue(s.pos(e).getX() < 1100, "atterra prima del tiratore: " + s.pos(e).getX());
            s.run(0.1);
            LogTest.assertEquals(1, c.nFacing, "non si gira mentre si raccoglie");
            s.run(2.5);
            LogTest.assertEquals(bShooter ? 1 : -1, c.nFacing, bShooter ? "guarda chi ha sparato" : "guarda l'esplosione");
        }
    }

    /** Su un pendio che scende nel verso del volo il corpo si distende lungo il pendio, testa a valle. */
    private static void testLiesAlongSlope() {
        Scene s = new Scene();
        // Rampa di pendenza 0.5 (26.6 gradi) che scende verso destra fino al suolo.
        for (int x = 0; x < 600; x++) TerrainCollisionTest.fill(s.m, x, FLOOR - 300 + x / 2, x + 1, FLOOR, TerrainMask.DIRT);
        Entity e = Bodies.character(s.w, 200, FLOOR - 200 - R - 5, sheet(3, 3, 3), 0, SETTINGS);
        s.run(0.5);
        s.x.explode(s.pos(e).getX() - 25, s.pos(e).getY() + 5, 30, PUSH * 0.4);
        s.w.update(DT);
        CharacterComponent c = s.ch(e);
        LogTest.assertEquals(State.BLOWN, c.state, "sbalzato");
        double fSum = 0;
        int n = 0;
        for (int i = 0; i < 2000 && c.state == State.BLOWN && s.pos(e).getX() < 560; i++) {
            s.w.update(DT);
            if (c.fLying > 0.99 && s.pos(e).getX() > 260) {
                fSum += c.fTilt;
                n++;
            }
        }
        LogTest.assertTrue(n > 10, "scivola disteso sulla rampa: " + n + " step");
        double fSlope = Math.toDegrees(Math.atan(0.5));
        near(90 + fSlope, fSum / n, 8, "disteso lungo il pendio");
    }

    /** Esplosione nello stesso step in cui tocca terra: vince la spinta, non l'atterraggio. */
    private static void testBlownOnLandingStep() {
        Scene s = new Scene();
        Entity e = Bodies.character(s.w, 600, FLOOR - R - 60, sheet(3, 3, 3), 0, SETTINGS);
        int nSteps = 0;
        while (s.ch(e).state != State.GROUNDED && nSteps < 1000) {
            s.w.update(DT);
            nSteps++;
        }
        Scene t = new Scene();
        Entity f = Bodies.character(t.w, 600, FLOOR - R - 60, sheet(3, 3, 3), 0, SETTINGS);
        for (int i = 0; i < nSteps - 1; i++) t.w.update(DT);
        t.x.explode(580, FLOOR, 40, PUSH);
        t.w.update(DT);
        LogTest.assertEquals(State.BLOWN, t.ch(f).state, "sbalzato");
        LogTest.assertTrue(!t.w.getComponent(f, SleepComponent.class).bAsleep && t.vel(f).length() > 150, "vola davvero");
    }

    private static void testBulk() {
        double[] v = new double[2];
        for (int k = 0; k < 2; k++) {
            Scene s = new Scene();
            Entity e = s.standing(300, sheet(3, 3, k == 0 ? 5 : 1));
            s.x.explode(250, FLOOR - 5, 40, PUSH);
            s.w.update(DT);
            v[k] = s.vel(e).length();
        }
        near(0.7 / 1.3, v[0] / v[1], 0.7 / 1.3 * 0.01, "stazza 5 contro 1");
    }

    /** Spinta che da' fSpeed a un personaggio normale con il centro a 50 px dall'esplosione. */
    private static double pushFor(double fSpeed) {
        double fBlast = 40 * ExplosionSettings.defaults().blastFactor();
        return fSpeed / ExplosionSystem.speedFor(50 - R, fBlast, 1.0, Bodies.CHARACTER_MASS);
    }

    private static void testWeakPush() {
        Scene s = new Scene();
        Entity e = s.standing(300);
        s.x.explode(250, s.pos(e).getY(), 40, pushFor(50));
        s.w.update(DT);
        near(50, s.vel(e).length(), 0.5, "spinta da 50 px/s");
        LogTest.assertEquals(State.AIRBORNE, s.ch(e).state, "spostato, non sbalzato");
        s.untilGrounded(e, 5);
    }

    /** Conta la spinta, non la velocita' totale: chi cade veloce non vola via per un soffio. */
    private static void testWeakPushOnFastFall() {
        Scene s = new Scene();
        Entity e = Bodies.character(s.w, 300, 100, sheet(3, 3, 3), 0, SETTINGS);
        s.run(0.4);
        LogTest.assertTrue(s.vel(e).getY() > SETTINGS.blownSpeed() + 60, "cade veloce");
        s.x.explode(250, s.pos(e).getY(), 40, pushFor(50));
        s.w.update(DT);
        LogTest.assertEquals(State.AIRBORNE, s.ch(e).state, "resta in caduta");
    }
}
