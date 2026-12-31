package tests;

import animation.Animation;
import animation.Contact;
import animation.Look;
import java.util.Set;
import java.util.EnumMap;
import game.character.RiseRules;
import graphics.puppet.RiseLayout;
import core.Settings;
import core.config.CharacterSheet;
import core.log.Log;
import core.log.LogLevel;
import ecs.components.CharacterComponent;
import ecs.components.CharacterComponent.State;
import game.character.Tumble;
import graphics.puppet.Puppet;
import graphics.puppet.Puppet.Placed;
import graphics.puppet.PuppetParts;
import animation.Face;
import graphics.puppet.PuppetParts.Layer;
import graphics.puppet.PuppetParts.Part;
import graphics.puppet.PuppetParts.Sprite;
import graphics.puppet.PuppetPose;
import resources.TextureLoader;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Test headless dello scheletro e delle pose delle marionette. */
public class PuppetTest {

    private static final double[] BUILDS = {0.85, 1.0, 1.2};
    /** Centro del pugno rispetto al gomito e lunghezze degli arti, in unita' dello scheletro (misurati sul manichino). */
    private static final double FIST_X = -1.8, FIST_Y = 186.6;
    private static final double ELBOW_X = -12, ELBOW_Y = 189.52, KNEE_X = -10, KNEE_Y = 186.56;

    public static void runAllTests() throws Exception {
        Log.configure(LogLevel.OFF, Map.of(), null);
        try {
            Settings.load(Settings.DEFAULT_CONFIG_DIR, null);
            Log.configure(LogLevel.OFF, Map.of(), null);
            testFeetOnGround();
            testJointsConnected();
            testDrawOrder();
            testWalkCycle();
            testArmFollowsAim();
            testHandFollowsAim();
            testHeadLooks();
            testLookFromLean();
            testInactiveIgnoresAim();
            testStatePoses();
            testShortFallKeepsPose();
            testTiltIsContinuous();
            testRises();
            testShortRiseWhenUpright();
            testJumpPhases();
            testFeetFollowSlope();
            testGroundSlope();
        } finally {
            TextureLoader.clearCache();
            Settings.resetForTests();
            Log.configure(LogLevel.INFO, Map.of(), null);
        }
        System.out.println("TUTTI I TEST PUPPET PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    /** Suola misurata sui pixel veri della scarpa: 7 unita' sono meno di 0.5 px a grandezza di gioco. */
    private static void testFeetOnGround() {
        for (double fBuild : BUILDS) {
            Sprite mShin = PuppetParts.build(sheet(fBuild), 0xFF3F73C4).get(Part.SHIN, false, PuppetParts.LEVELS.length - 1);
            List<PuppetPose> mPoses = new ArrayList<>();
            for (double t = 0; t < 3; t += 0.5) {
                mPoses.add(PuppetPose.of(grounded(), false, 0, 0, t, 36));
                mPoses.add(PuppetPose.of(crouched(), true, 0, 0, t, 36));
            }
            for (int i = 0; i < 20; i++) mPoses.add(PuppetPose.of(walking(i * 1.7), true, 0, 0, 0, 36));
            mPoses.add(PuppetPose.of(airborne(0.5), true, 0, -200, 0, 36));
            for (PuppetPose p : mPoses) {
                double fLowest = Double.NEGATIVE_INFINITY;
                for (Placed q : Puppet.layout(p, fBuild)) {
                    if (q.part() == Part.SHIN && q.layer() == Layer.FULL) fLowest = Math.max(fLowest, lowest(mShin, q));
                }
                assertNear(0, fLowest, 7, "piede a terra, corporatura " + fBuild + ", " + p);
            }
        }
    }

    private static double lowest(Sprite s, Placed q) {
        double fMax = Double.NEGATIVE_INFINITY;
        for (int y = 0; y < s.texture().getHeight(); y++) {
            for (int x = 0; x < s.texture().getWidth(); x++) {
                if (s.texture().getPixel(x, y) >>> 24 < 128) continue;
                fMax = Math.max(fMax, at(q, (x + 0.5 - s.pivotX()) * s.scale(), (y + 0.5 - s.pivotY()) * s.scale())[1]);
            }
        }
        return fMax;
    }

    private static void testJointsConnected() {
        for (PuppetPose p : allPoses()) {
            for (double fBuild : BUILDS) {
                List<Placed> l = Puppet.layout(p, fBuild);
                for (boolean bFar : new boolean[] {false, true}) {
                    assertJoint(find(l, Part.UPPER_ARM, bFar), ELBOW_X, ELBOW_Y, find(l, Part.FOREARM, bFar), "gomito");
                    assertJoint(find(l, Part.THIGH, bFar), KNEE_X, KNEE_Y, find(l, Part.SHIN, bFar), "ginocchio");
                }
            }
        }
    }

    private static void assertJoint(Placed mUpper, double x, double y, Placed mLower, String mName) {
        double[] v = at(mUpper, x, y);
        assertNear(v[0], mLower.x(), 0.01, mName + " x");
        assertNear(v[1], mLower.y(), 0.01, mName + " y");
    }

    /** Dal piu' lontano. In ogni arto prima i contorni e poi gli interni, che li coprono alla giuntura. */
    private static void testDrawOrder() {
        List<Placed> l = Puppet.layout(PuppetPose.of(grounded(), false, 0, 0, 0, 36), 1);
        LogTest.assertEquals(19, l.size(), "pezzi da disegnare");
        for (int i = 0; i < l.size(); i++) LogTest.assertEquals(i < 8, l.get(i).far(), "prima gli arti dietro");
        Part[][] mLimbs = {{Part.UPPER_ARM, Part.FOREARM}, {Part.THIGH, Part.SHIN}};
        for (Part[] mLimb : mLimbs) {
            for (boolean bFar : new boolean[] {false, true}) {
                int nInk = Math.max(l.indexOf(find(l, mLimb[0], bFar)), l.indexOf(find(l, mLimb[1], bFar)));
                int nCore = Math.min(l.indexOf(find(l, mLimb[0], Layer.CORE, bFar)), l.indexOf(find(l, mLimb[1], Layer.CORE, bFar)));
                LogTest.assertTrue(nInk < nCore, "interni sopra i contorni: " + mLimb[0]);
            }
        }
        int nTorso = l.indexOf(find(l, Part.TORSO, false));
        LogTest.assertTrue(nTorso > l.indexOf(find(l, Part.THIGH, Layer.CORE, false)), "busto sopra le gambe");
        LogTest.assertTrue(nTorso > l.indexOf(find(l, Part.UPPER_ARM, false)), "contorno della spalla dietro il busto");
        LogTest.assertTrue(nTorso < l.indexOf(find(l, Part.UPPER_ARM, Layer.OPEN, false)), "braccio davanti al busto");
        LogTest.assertTrue(l.indexOf(find(l, Part.HEAD, false)) > nTorso, "testa sopra il busto");
        LogTest.assertTrue(l.get(18).part() == Part.UPPER_ARM && l.get(18).layer() == Layer.CORE, "braccio vicino davanti a tutto");
    }

    private static void testWalkCycle() {
        PuppetPose a = PuppetPose.of(walking(0), false, 0, 0, 1, 36);
        PuppetPose b = PuppetPose.of(walking(34), false, 0, 0, 2, 36);
        PuppetPose h = PuppetPose.of(walking(17), false, 0, 0, 3, 36);
        List<Placed> la = Puppet.layout(a, 1), lb = Puppet.layout(b, 1);
        for (int i = 0; i < la.size(); i++) {
            assertNear(la.get(i).x(), lb.get(i).x(), 1e-6, "ciclo x");
            assertNear(la.get(i).y(), lb.get(i).y(), 1e-6, "ciclo y");
            assertNear(la.get(i).angle(), lb.get(i).angle(), 1e-6, "ciclo angolo");
        }
        LogTest.assertTrue(Math.abs(a.nearKnee() - a.farKnee()) > 20, "gambe diverse tra loro");
        assertNear(a.nearThigh(), h.farThigh(), 1e-6, "cosce scambiate");
        assertNear(a.farThigh(), h.nearThigh(), 1e-6, "cosce scambiate");
        assertNear(a.nearKnee(), h.farKnee(), 1e-6, "ginocchia scambiate");
        assertNear(a.farKnee(), h.nearKnee(), 1e-6, "ginocchia scambiate");
    }

    private static void testArmFollowsAim() {
        for (int nFacing : new int[] {1, -1}) {
            for (int nDeg = -180; nDeg < 180; nDeg += 15) {
                for (CharacterComponent c : List.of(grounded(), crouched(), walking(5))) {
                    c.nFacing = nFacing;
                    c.fAim = Math.toRadians(nDeg);
                    List<Placed> l = Puppet.layout(PuppetPose.of(c, true, 0, 0, 0.7, 36), 1);
                    Placed mShoulder = find(l, Part.UPPER_ARM, false);
                    double[] v = at(find(l, Part.FOREARM, false), FIST_X, FIST_Y);
                    // La figura si disegna specchiata se guarda a sinistra.
                    double fAngle = Math.atan2(v[1] - mShoulder.y(), (v[0] - mShoulder.x()) * nFacing);
                    double fError = Math.toDegrees(Math.IEEEremainder(fAngle - c.fAim, 2 * Math.PI));
                    LogTest.assertTrue(Math.abs(fError) < 15, "mira " + nDeg + " verso " + nFacing + ": errore " + fError);
                }
            }
        }
    }

    private static void testInactiveIgnoresAim() {
        CharacterComponent a = grounded(), b = grounded();
        b.fAim = -1;
        LogTest.assertTrue(PuppetPose.of(a, false, 0, 0, 0, 36).equals(PuppetPose.of(b, false, 0, 0, 0, 36)), "chi non e' attivo non mira");
        LogTest.assertTrue(!PuppetPose.of(a, true, 0, 0, 0, 36).equals(PuppetPose.of(b, true, 0, 0, 0, 36)), "l'attivo mira");
    }

    private static void testStatePoses() {
        PuppetPose g = PuppetPose.of(grounded(), false, 0, 0, 0, 36);
        PuppetPose a = PuppetPose.of(airborne(0.5), false, 0, -200, 0, 36);
        PuppetPose f = PuppetPose.of(airborne(0.5), false, 0, 300, 0, 36);
        PuppetPose b = PuppetPose.of(blown(0.5), true, 200, -200, 0, 36);
        LogTest.assertTrue(!g.equals(a) && !g.equals(b) && !a.equals(b) && !a.equals(f), "pose diverse");
        LogTest.assertTrue(b.face() == Face.SHOCKED, "sbalzato spaventato");
        LogTest.assertTrue(a.face() == Face.NORMAL && PuppetPose.of(airborne(0.5), true, 0, 0, 0, 36).face() == Face.NORMAL, "in aria normale");
        LogTest.assertTrue(g.face() == Face.NORMAL, "non attivo normale");
        LogTest.assertTrue(PuppetPose.of(grounded(), true, 0, 0, 0, 36).face() == Face.AIMING, "attivo e fermo mira");
        LogTest.assertTrue(PuppetPose.of(crouched(), true, 0, 0, 0, 36).face() == Face.AIMING, "attivo e abbassato mira");
        LogTest.assertTrue(PuppetPose.of(walking(3), true, 0, 0, 0, 36).face() == Face.NORMAL, "in cammino normale");
    }

    /** Un gradino in discesa dura pochi step in aria: le braccia non devono scattare in alto. */
    private static void testShortFallKeepsPose() {
        PuppetPose g = PuppetPose.of(grounded(), false, 0, 0, 0, 36);
        PuppetPose s = PuppetPose.of(airborne(1 / 60.0), false, 0, 10, 0, 36);
        assertNear(g.nearArm(), s.nearArm(), 25, "braccio quasi fermo");
    }

    /** Partendo in piedi e girando del tutto la figura non scatta mai; da steso sta vicino al terreno. */
    private static void testTiltIsContinuous() {
        CharacterComponent c = blown(1);
        double[] mLast = null;
        for (double f = 0; f <= 720; f += 2) {
            c.fTilt = f;
            Placed q = find(Puppet.layout(PuppetPose.of(c, false, 300, 100, 1, 36), 1), Part.TORSO, false);
            if (mLast != null) LogTest.assertTrue(Math.hypot(q.x() - mLast[0], q.y() - mLast[1]) < 40, "scatto a " + f + " gradi");
            mLast = new double[] {q.x(), q.y()};
            if (f % 180 == 90) LogTest.assertTrue(q.y() > -300, "steso vicino a terra: " + q.y());
        }
    }

    /** Scarto ammesso tra il punto piu' basso di chi si rialza e il terreno (unita' dello scheletro). */
    /** Scatto massimo del busto tra due step (unita' dello scheletro: 13 = 1 px), e sui pendii piu' ripidi (39 gradi). */
    private static final double MAX_STEP = 42, MAX_STEEP_STEP = 80;
    /** Un po' piu' di RiseLayoutTest.GAP: qui conta anche il passaggio dalla posa disteso. */
    private static final double RISE_GAP = 64;

    /**
     * Si rialza (guidato da Tumble) nei tre modi, su pendii, corporature e versi diversi: senza scatti, ne' dentro il
     * terreno ne' sospeso, mani e piedi fermi dove hanno preso terra, per il tempo scritto nel file.
     */
    private static void testRises() {
        for (double fBuild : RiseLayoutTest.BUILDS) {
            PuppetPoints mPoints = new PuppetPoints(sheet(fBuild));
            for (String mId : List.of("rialzo_fatica", "rialzo_scattante", "rialzo_comico")) {
                for (double fSlope : RiseLayoutTest.SLOPES) {
                    for (boolean bTurns : new boolean[] {false, true}) checkRise(mId, fBuild, fSlope, bTurns, mPoints);
                }
            }
        }
    }

    private static void checkRise(String mId, double fBuild, double fSlope, boolean bTurns, PuppetPoints mPoints) {
        Animation a = Settings.animations().get(mId);
        LogTest.assertTrue(Settings.animations().rises(mId), "c'e' " + mId);
        CharacterComponent c = new CharacterComponent(sheet(fBuild), 0);
        c.enter(State.GROUNDED);
        c.bTouched = true;
        c.fLying = 1;
        c.fLieSlope = Math.toDegrees(Math.atan(fSlope));
        c.fTilt = 90 + c.fLieSlope;
        String mWhere = mId + ", pendio " + fSlope + ", corporatura " + fBuild + (bTurns ? ", si volta" : "") + ", a ";
        double fMaxStep = Math.abs(fSlope) > 0.6 ? MAX_STEEP_STEP : MAX_STEP;
        // Chi e' disteso, e chi e' in piedi su un pendio, puo' essere gia' un po' dentro: il rialzo non deve peggiorare.
        double fLying = Math.max(RISE_GAP, mPoints.depth(Puppet.layout(PuppetPose.of(c, false, 0, 0, 1, 80), fBuild), x -> fSlope * x));
        double fStanding = Math.max(RISE_GAP, Math.max(standingDepth(fBuild, fSlope, mPoints), standingDepth(fBuild, -fSlope, mPoints)));
        double fLast = a.keys().get(a.keys().size() - 2).at();
        double[] mLast = null;
        Map<Contact, double[]> mHolds = new EnumMap<>(Contact.class);
        int nSteps = 0;
        do {
            Tumble.update(c, 0, 0, true, 0, -1, k -> a, 1 / 120.0);
            nSteps++;
            boolean bTurned = bTurns && c.nFacing == 1 && c.fRise >= a.turnAroundAt();
            if (bTurned) c.nFacing = -1;
            Puppet.Ground g = x -> fSlope * x * c.nFacing;
            List<Placed> l = c.bRising ? RiseLayout.layout(c, false, 1, g, g) : Puppet.layout(PuppetPose.of(c, false, 0, 0, 1, 80), fBuild, g, true);
            String mAt = mWhere + c.fRise;
            Placed q = find(l, Part.TORSO, false);
            double[] mNow = {q.x() * c.nFacing, q.y()};
            double fStep = mLast == null ? 0 : Math.hypot(mNow[0] - mLast[0], mNow[1] - mLast[1]);
            LogTest.assertTrue(bTurned || fStep < fMaxStep, "scatto di " + fStep + ": " + mAt);
            mLast = mNow;
            double fDepth = mPoints.depth(l, g);
            double fAllowed = !c.bRising || c.fRise > fLast ? fStanding : Tumble.entry(c) < 1 ? fLying : RISE_GAP;
            LogTest.assertTrue(fDepth <= fAllowed + 3, "dentro il terreno di " + fDepth + ": " + mAt);
            Animation.Span s = a.span(c.fRise);
            boolean bJump = a.keys().get(s.from()).contacts().isEmpty() || a.keys().get(s.to()).contacts().isEmpty();
            LogTest.assertTrue(bJump || fDepth >= -RISE_GAP, "sospeso di " + -fDepth + ": " + mAt);
            if (bTurned) mHolds.clear();
            if (!c.bRising || Tumble.entry(c) < 1) continue;
            Set<Contact> mHeld = RiseLayoutTest.held(a, c.fRise);
            mHolds.keySet().retainAll(mHeld);
            for (Contact k : mHeld) {
                double[] p = RiseLayoutTest.point(l, k, fBuild);
                double fSlide = RiseLayoutTest.slide(k, p, mHolds.computeIfAbsent(k, x -> p));
                LogTest.assertTrue(fSlide <= RiseLayoutTest.KNEE_SLIDE && (c.fRise > fLast || fSlide <= RiseLayoutTest.slideLimit(k)), k + " scivola di " + fSlide + ": " + mAt);
            }
        } while (c.bRising && nSteps < 1000);
        LogTest.assertTrue(!c.bRising && c.fTilt == 0, "in piedi: " + mWhere);
        assertNear(a.duration() * 120, nSteps, 2, "dura quanto dice il file: " + mWhere);
    }

    private static double standingDepth(double fBuild, double fSlope, PuppetPoints mPoints) {
        CharacterComponent c = new CharacterComponent(sheet(fBuild), 0);
        c.enter(State.GROUNDED);
        Puppet.Ground g = x -> fSlope * x;
        return mPoints.depth(Puppet.layout(PuppetPose.of(c, false, 0, 0, 1, 80), fBuild, g, true), g);
    }

    /** Chi si ferma quasi dritto si raddrizza in fretta. */
    private static void testShortRiseWhenUpright() {
        CharacterComponent c = grounded();
        c.fTilt = 20;
        RiseRules r = new RiseRules(Settings.animations());
        int nSteps = 0;
        do {
            Tumble.update(c, 0, 0, true, 0, -1, r::choose, 1 / 120.0);
            LogTest.assertEquals("raddrizzarsi", c.mRise.id(), "animazione scelta");
            nSteps++;
        } while (c.bRising && nSteps < 1000);
        assertNear(0.42 * 120, nSteps, 2, "rialzo breve");
    }

    /** Si accuccia, si distende allo stacco, raccoglie le gambe in alto e le ridistende scendendo. */
    private static void testJumpPhases() {
        CharacterComponent c = grounded();
        c.fWindup = 0.99;
        double fGather = PuppetPose.of(c, false, 0, 0, 0, 36).nearKnee();
        CharacterComponent j = airborne(0.2);
        j.bJumped = true;
        double fPush = PuppetPose.of(j, false, 0, -330, 0, 36).nearKnee();
        double fTuck = PuppetPose.of(j, false, 0, 0, 0, 36).nearKnee();
        double fReach = PuppetPose.of(j, false, 0, 330, 0, 36).nearKnee();
        LogTest.assertTrue(fGather > 80 && fPush < 20 && fTuck > 60 && fReach < 20,
                "ginocchia " + fGather + " " + fPush + " " + fTuck + " " + fReach);
    }

    /** Su un pendio entrambi i piedi seguono il terreno: ne' sospesi ne' dentro (28 unita' = 1.4 px, compreso lo spessore della suola). */
    private static void testFeetFollowSlope() {
        for (double fSlope : new double[] {-0.8, -0.4, 0, 0.4, 0.8}) {
            for (CharacterComponent c : List.of(grounded(), crouched())) {
                List<Placed> l = Puppet.layout(PuppetPose.of(c, false, 0, 0, 0, 36), 1, x -> fSlope * x + 30, true);
                for (boolean bFar : new boolean[] {false, true}) {
                    Placed q = find(l, Part.SHIN, bFar);
                    double fLowest = Double.NEGATIVE_INFINITY;
                    for (double[] v : new double[][] {{-50, 240}, {-31, 249}, {0, 254}, {60, 254}, {114, 249}, {130, 242}}) {
                        fLowest = Math.max(fLowest, at(q, v[0], v[1])[1]);
                    }
                    assertNear(fSlope * at(q, 30, 254)[0] + 30, fLowest, 28, "piede sul pendio " + fSlope + ", lontano " + bFar);
                }
            }
        }
    }

    /** Pendenza letta dalle animazioni: positiva in discesa, zero dove il terreno manca. */
    private static void testGroundSlope() {
        Puppet.Ground mDown = x -> x, mHole = x -> x > 0 ? Double.NaN : 0;
        assertNear(45, mDown.slope(), 1e-9, "discesa a 45 gradi");
        assertNear(0, mHole.slope(), 0, "terreno mancante");
        assertNear(0, Puppet.Ground.FLAT.slope(), 0, "in piano");
    }

    // ---- aiuti ----

    private static List<PuppetPose> allPoses() {
        List<PuppetPose> l = new ArrayList<>();
        for (double t = 0; t < 2; t += 0.23) {
            l.add(PuppetPose.of(grounded(), true, 0, 0, t, 36));
            l.add(PuppetPose.of(crouched(), false, 0, 0, t, 36));
            l.add(PuppetPose.of(walking(t * 50), true, 0, 0, t, 36));
            l.add(PuppetPose.of(airborne(t), true, 50, 400 * (t - 1), t, 36));
            l.add(PuppetPose.of(blown(t), true, 300, 100, t, 36));
        }
        return l;
    }

    private static Placed find(List<Placed> l, Part mPart, boolean bFar) {
        return find(l, mPart, Layer.FULL, bFar);
    }

    private static Placed find(List<Placed> l, Part mPart, Layer mLayer, boolean bFar) {
        return l.stream().filter(p -> p.part() == mPart && p.layer() == mLayer && p.far() == bFar).findFirst().orElseThrow();
    }

    /** Punto del pezzo (rispetto al perno) nelle coordinate della figura. */
    private static double[] at(Placed p, double x, double y) {
        double c = Math.cos(p.angle()), s = Math.sin(p.angle());
        return new double[] {p.x() + x * c - y * s, p.y() + x * s + y * c};
    }

    private static CharacterComponent grounded() {
        CharacterComponent c = new CharacterComponent(sheet(1), 0);
        c.enter(State.GROUNDED);
        return c;
    }

    private static CharacterComponent crouched() {
        CharacterComponent c = grounded();
        c.bCrouched = true;
        return c;
    }

    private static CharacterComponent walking(double fWalked) {
        CharacterComponent c = grounded();
        c.bWalking = true;
        c.fWalked = fWalked;
        return c;
    }

    private static CharacterComponent airborne(double fStateTime) {
        CharacterComponent c = new CharacterComponent(sheet(1), 0);
        c.fStateTime = fStateTime;
        return c;
    }

    private static CharacterComponent blown(double fStateTime) {
        CharacterComponent c = airborne(0);
        c.enter(State.BLOWN);
        c.fStateTime = fStateTime;
        c.fTilt = 62 * Math.min(1, fStateTime / 0.12);
        return c;
    }

    private static CharacterSheet sheet(double fBuild) {
        return new CharacterSheet("prova", "Prova", "", "", "", 0, 0xFFB97A50, fBuild, 3, 3, 3, 3, 3, 3);
    }

    private static void assertNear(double fExpected, double fActual, double fTolerance, String mMessage) {
        LogTest.assertTrue(Math.abs(fExpected - fActual) <= fTolerance, mMessage + ": atteso " + fExpected + ", ottenuto " + fActual);
    }

    /** L'arma sta nella mano, orientata come la mira. */
    private static void testHandFollowsAim() {
        CharacterComponent c = new CharacterComponent(Settings.teams().get(0).members().get(0), 0);
        c.enter(CharacterComponent.State.GROUNDED);
        for (int nDeg : new int[] {-60, 0, 45}) {
            c.fAim = Math.toRadians(nDeg);
            Puppet.Hand h = Puppet.hand(Puppet.layout(PuppetPose.of(c, true, 0, 0, 0, 80), 1));
            LogTest.assertTrue(Math.abs(Math.toDegrees(Math.IEEEremainder(h.angle() - c.fAim, 2 * Math.PI))) < 1, "angolo a " + nDeg);
            LogTest.assertTrue(h.x() > 80, "davanti al corpo a " + nDeg + ": " + h.x());
        }
    }

    private static double headWorldAngle(PuppetPose p) {
        Placed h = find(Puppet.layout(p, 1), Part.HEAD, false);
        return -Math.toDegrees(h.angle());
    }

    /** Testa verso un punto: entro i limiti del collo, specchiata se il punto e' dietro; vale nei due versi. */
    private static void testHeadLooks() {
        PuppetPose p = PuppetPose.of(grounded(), false, 0, 0, 0, 80);
        Look k = Settings.animations().cast().look();
        for (int nFacing : new int[] {1, -1}) {
            double fUp30 = -100 * Math.tan(Math.toRadians(30));
            PuppetPose mFront = p.lookingAt(100 * nFacing, fUp30, nFacing);
            assertNear(30, mFront.head(), 1e-6, "in alto davanti");
            assertNear(30, headWorldAngle(mFront), 1e-6, "testa disegnata a 30 gradi");
            LogTest.assertTrue(!mFront.mirrorHead(), "davanti non si specchia");
            assertNear(k.up(), p.lookingAt(10 * nFacing, -200, nFacing).head(), 1e-6, "limite in alto");
            assertNear(-k.down(), p.lookingAt(10 * nFacing, 200, nFacing).head(), 1e-6, "limite in basso");
            assertNear(-k.up(), p.lookingAt(-10 * nFacing, -200, nFacing).head(), 1e-6, "limite in alto, dietro");
            assertNear(k.down(), p.lookingAt(-10 * nFacing, 200, nFacing).head(), 1e-6, "limite in basso, dietro");
            PuppetPose mBack = p.lookingAt(-100 * nFacing, fUp30, nFacing);
            LogTest.assertTrue(mBack.mirrorHead(), "dietro si specchia");
            assertNear(-30, mBack.head(), 1e-6, "specchiata gira dal lato opposto");
        }
        LogTest.assertTrue(!p.mirrorHead(), "senza bersaglio la testa resta com'e'");
    }

    /** Col busto inclinato la testa punta comunque al bersaglio. */
    private static void testLookFromLean() {
        PuppetPose p = PuppetPose.of(crouched(), false, 0, 0, 0, 80);
        LogTest.assertTrue(p.lean() > 20, "abbassato = busto inclinato");
        assertNear(-10, headWorldAngle(p.lookingAt(100, 100 * Math.tan(Math.toRadians(10)), 1)), 1e-6, "direzione nel mondo");
    }
}
