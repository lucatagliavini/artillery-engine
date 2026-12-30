package tests;

import animation.Animation;
import animation.AnimationReader;
import animation.Contact;
import core.Settings;
import core.config.CharacterSheet;
import graphics.puppet.CharacterRenderSystem;
import graphics.puppet.LimbSolver;
import graphics.puppet.Puppet;
import graphics.puppet.PuppetParts;
import graphics.puppet.Puppet.Placed;
import graphics.puppet.PuppetParts.Layer;
import graphics.puppet.PuppetParts.Part;
import graphics.puppet.RiseLayout;
import terrain.TerrainMask;

import java.nio.file.Files;
import java.util.List;
import java.util.Set;

/** Test degli appoggi di chi si rialza: mani, ginocchia e piedi fermi sul terreno, niente dentro il terreno. */
public class RiseLayoutTest {

    static final double[] SLOPES = {-0.8, -0.4, 0, 0.4, 0.8}, BUILDS = {0.8, 1, 1.25};
    /** Slittamento ammesso (2 e 4 px a grandezza di gioco) e distanza ammessa dal terreno. */
    static final double GRIP_SLIDE = 26, KNEE_SLIDE = 52, GAP = 60;

    private static final String RISE = """
            {"avanza": "stato", "appoggio": "punti", "durata": 1, "pose": [
              {"a": 0, "appoggi": ["pancia"], "rotazione": 90, "sposta": -0.09, "pendenza": 1, "angoli": {"busto": 0, "testa": 10, "braccio_vicino": 6,
                "gomito_vicino": 112, "braccio_lontano": -72, "gomito_lontano": 150, "coscia_vicina": 2, "ginocchio_vicino": 4, "coscia_lontana": -4, "ginocchio_lontano": 6}},
              {"a": 0.2, "appoggi": ["pancia", "mano_vicina", "mano_lontana"], "rotazione": 90, "sposta": -0.09, "pendenza": 1, "angoli": {"busto": 0, "testa": 20, "braccio_vicino": 6,
                "gomito_vicino": 112, "braccio_lontano": -72, "gomito_lontano": 150, "coscia_vicina": 4, "ginocchio_vicino": 6, "coscia_lontana": 0, "ginocchio_lontano": 6}},
              {"a": 0.5, "appoggi": ["mano_vicina", "mano_lontana", "ginocchio_vicino", "ginocchio_lontano"], "sposta": -0.15, "pendenza": 1, "angoli": {"busto": 76, "testa": 20,
                "braccio_vicino": -10, "gomito_vicino": 30, "braccio_lontano": -50, "gomito_lontano": 100, "coscia_vicina": -20, "ginocchio_vicino": 85, "coscia_lontana": -26, "ginocchio_lontano": 79}},
              {"a": 0.8, "appoggi": ["piede_vicino", "piede_lontano"], "rotazione": 0, "sposta": -0.15, "angoli": {"busto": 30, "testa": 10,
                "braccio_vicino": 30, "gomito_vicino": 40, "braccio_lontano": 30, "gomito_lontano": 40, "coscia_vicina": 80, "ginocchio_vicino": 90, "coscia_lontana": 80, "ginocchio_lontano": 90}},
              {"a": 1, "appoggi": ["piede_vicino", "piede_lontano"], "angoli": {"busto": 0, "testa": 0,
                "braccio_vicino": 4, "gomito_vicino": 14, "braccio_lontano": 6, "gomito_lontano": 14, "coscia_vicina": -4, "ginocchio_vicino": 3, "coscia_lontana": 8, "ginocchio_lontano": 5}}
            ]}
            """;

    public static void runAllTests() throws Exception {
        try {
            Settings.load(Settings.DEFAULT_CONFIG_DIR, null);
            testLimbSolver();
            testHoldsDoNotSlide();
            testNothingBelowGround();
            testMissingGround();
            testRiseGround();
        } finally {
            Settings.resetForTests();
        }
        System.out.println("TUTTI I TEST RISELAYOUT PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    private static Animation rise() throws Exception {
        return AnimationReader.read(AnimationReaderTest.write(Files.createTempDirectory("animazioni"), "prova", RISE));
    }

    /** Punto (dx, dy) rispetto a un giunto girato di fDegrees antiorari. */
    private static double[] turned(double dx, double dy, double fDegrees) {
        double c = Math.cos(Math.toRadians(fDegrees)), s = Math.sin(Math.toRadians(fDegrees));
        return new double[] {dx * c + dy * s, -dx * s + dy * c};
    }

    private static void testLimbSolver() {
        for (double fDir = -180; fDir < 180; fDir += 15) {
            for (double d : new double[] {60, 150, 300, 370, 600}) {
                double x = d * Math.sin(Math.toRadians(fDir)), y = d * Math.cos(Math.toRadians(fDir));
                LimbSolver.Bend a = LimbSolver.arm(x, y);
                double[] e = turned(-12, 189.52, a.upper()), f = turned(0, 187, a.upper() + a.lower());
                checkLimb(a, e[0] + f[0], e[1] + f[1], x, y, 370, "braccio");
                for (double fBuild : BUILDS) {
                    LimbSolver.Bend b = LimbSolver.leg(x, y, fBuild);
                    double[] k = turned(-10, 186.56, b.upper()), p = turned(30 * Math.sqrt(fBuild), 254, b.upper() - b.lower());
                    // Piu' corta della differenza tra stinco e coscia non puo' diventare.
                    if (d > 80) checkLimb(b, k[0] + p[0], k[1] + p[1], x, y, 430, "gamba");
                }
            }
        }
    }

    private static void checkLimb(LimbSolver.Bend b, double fx, double fy, double x, double y, double fReach, String mWhat) {
        LogTest.assertTrue(Double.isFinite(b.upper()) && b.lower() >= 0 && b.lower() <= 180, mWhat + ": piega " + b);
        double d = Math.hypot(x, y);
        if (d <= fReach + 1e-6) {
            MathUtilsTest.assertNear(0, Math.hypot(fx - x, fy - y), 1e-6, mWhat + ": punto raggiunto a " + d);
        } else {
            LogTest.assertTrue(Math.hypot(fx, fy) > fReach, mWhat + " teso: " + Math.hypot(fx, fy));
            MathUtilsTest.assertNear(0, (fx * y - fy * x) / d, 1e-6, mWhat + " verso il punto");
        }
    }

    /** Dove sta un appoggio di un arto: pugno, ginocchio o centro della suola. */
    static double[] point(List<Placed> l, Contact c, double fBuild) {
        boolean bFar = c == Contact.mano_lontana || c == Contact.ginocchio_lontano || c == Contact.piede_lontano;
        Part mPart = c == Contact.mano_vicina || c == Contact.mano_lontana ? Part.FOREARM : Part.SHIN;
        Placed p = l.stream().filter(q -> q.part() == mPart && q.layer() == Layer.FULL && q.far() == bFar).findFirst().orElseThrow();
        double[] v = switch (c) {
            case mano_vicina, mano_lontana -> turned(0, 187, -Math.toDegrees(p.angle()));
            case piede_vicino, piede_lontano -> turned(30 * Math.sqrt(fBuild), 254, -Math.toDegrees(p.angle()));
            default -> new double[] {0, 0};
        };
        return new double[] {p.x() + v[0], p.y() + v[1]};
    }

    /** Appoggi tenuti all'avanzamento u: quelli di entrambe le pose attorno. */
    static Set<Contact> held(Animation a, double u) {
        Animation.Span s = a.span(u);
        return a.keys().get(s.from()).contacts().stream().filter(a.keys().get(s.to()).contacts()::contains)
                .filter(c -> c != Contact.pancia && c != Contact.sedere).collect(java.util.stream.Collectors.toSet());
    }

    /** Strada fatta da un appoggio. Del piede conta quella orizzontale: senza caviglia, su un pendio la suola rolla tra tacco e punta. */
    static double slide(Contact c, double[] p, double[] mStart) {
        boolean bFoot = c == Contact.piede_vicino || c == Contact.piede_lontano;
        return Math.hypot(p[0] - mStart[0], bFoot ? 0 : p[1] - mStart[1]);
    }

    static double slideLimit(Contact c) {
        return c == Contact.ginocchio_vicino || c == Contact.ginocchio_lontano ? KNEE_SLIDE : GRIP_SLIDE;
    }

    private static void testHoldsDoNotSlide() throws Exception {
        Animation a = rise();
        for (double fSlope : SLOPES) {
            for (double fBuild : BUILDS) {
                for (Contact c : Contact.values()) {
                    double[] mStart = null;
                    for (int i = 0; i <= 200; i++) {
                        double u = i / 200.0;
                        if (!held(a, u).contains(c)) {
                            mStart = null;
                            continue;
                        }
                        double[] p = point(RiseLayout.layout(a, u, null, fBuild, x -> fSlope * x), c, fBuild);
                        if (mStart == null) mStart = p;
                        double d = slide(c, p, mStart);
                        LogTest.assertTrue(d <= slideLimit(c), c + " scivola di " + d + " a " + u + ", pendio " + fSlope + ", corporatura " + fBuild);
                    }
                }
            }
        }
    }

    private static void testNothingBelowGround() throws Exception {
        Animation a = rise();
        for (double fBuild : BUILDS) {
            PuppetPoints mPoints = new PuppetPoints(new CharacterSheet("t", "T", "", "", "", 0, 0xFFB97A50, fBuild, 3, 3, 3, 3, 3, 3));
            for (double fSlope : SLOPES) {
                Puppet.Ground g = x -> fSlope * x;
                for (int i = 0; i <= 200; i++) {
                    double d = mPoints.depth(RiseLayout.layout(a, i / 200.0, null, fBuild, g), g);
                    LogTest.assertTrue(Math.abs(d) <= GAP, "distanza dal terreno " + d + " a " + i / 200.0 + ", pendio " + fSlope + ", corporatura " + fBuild);
                }
            }
        }
    }

    private static void testMissingGround() throws Exception {
        Animation a = rise();
        for (Puppet.Ground g : List.<Puppet.Ground>of(x -> x > 100 ? Double.NaN : 0, x -> Double.NaN)) {
            for (int i = 0; i <= 200; i++) {
                for (Placed p : RiseLayout.layout(a, i / 200.0, null, 1, g)) {
                    LogTest.assertTrue(Double.isFinite(p.x()) && Double.isFinite(p.y()) && Double.isFinite(p.angle()), "valori finiti a " + i);
                    LogTest.assertTrue(Math.abs(p.y()) < 1100, "vicino al terreno: " + p.y());
                }
            }
        }
    }

    /** Terreno attorno a chi si rialza con i piedi in (150, fFeet), in px, a dx px da lui. */
    private static double ground(TerrainMask m, double fFeet, int nFacing, double dx) {
        double k = 80.0 / PuppetParts.FIGURE_HEIGHT;
        return CharacterRenderSystem.riseGround(m, 150, fFeet, 80, nFacing).at(dx / k) * k;
    }

    private static void testRiseGround() {
        TerrainMask m = new TerrainMask(300, 300);
        for (int x = 0; x < 300; x++) for (int y = (int) (75 + 0.5 * x); y < 300; y++) m.set(x, y, TerrainMask.DIRT);
        for (int dx : new int[] {-70, -30, 0, 30, 70}) {
            MathUtilsTest.assertNear(0.5 * dx, ground(m, 150, 1, dx), 1.5, "pendio a " + dx);
            MathUtilsTest.assertNear(-0.5 * dx, ground(m, 150, -1, dx), 1.5, "girato, pendio a " + dx);
        }
        TerrainMask mCave = new TerrainMask(300, 300);
        TerrainCollisionTest.fill(mCave, 0, 0, 300, 110, TerrainMask.DIRT);
        TerrainCollisionTest.fill(mCave, 0, 150, 300, 300, TerrainMask.DIRT);
        for (int dx : new int[] {-60, 0, 60}) MathUtilsTest.assertNear(0, ground(mCave, 150, 1, dx), 1.5, "il pavimento, non il soffitto");
        TerrainMask mWall = new TerrainMask(300, 300);
        TerrainCollisionTest.fill(mWall, 0, 150, 160, 300, TerrainMask.DIRT);
        TerrainCollisionTest.fill(mWall, 0, 90, 130, 150, TerrainMask.DIRT);
        MathUtilsTest.assertNear(0, ground(mWall, 150, 1, -60), 1.5, "un muro non e' terreno");
        MathUtilsTest.assertNear(0, ground(mWall, 150, 1, 60), 1.5, "sul vuoto resta alla quota del bordo");
        TerrainMask mLedge = new TerrainMask(300, 300);
        TerrainCollisionTest.fill(mLedge, 0, 150, 300, 300, TerrainMask.DIRT);
        TerrainCollisionTest.fill(mLedge, 170, 138, 300, 150, TerrainMask.DIRT);
        MathUtilsTest.assertNear(-12, ground(mLedge, 150, 1, 60), 1.5, "sopra il gradino");
        for (int dx = -79; dx < 79; dx++) {
            LogTest.assertTrue(Math.abs(ground(mLedge, 150, 1, dx + 1) - ground(mLedge, 150, 1, dx)) <= 1.01, "nessun salto a " + dx);
        }
    }
}
