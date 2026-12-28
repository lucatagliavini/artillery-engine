package tests;

import core.log.Log;
import core.log.LogLevel;
import effects.climate.AmbientField;
import effects.climate.ClimateDef;
import effects.climate.ClimateDef.Element;
import effects.climate.ClimateDef.Gusts;
import effects.climate.Gust;

import java.util.List;
import java.util.Map;
import java.util.Random;

/** Test headless degli elementi portati dal vento attorno alla camera. */
public class AmbientFieldTest {

    static final double DT = 1.0 / 120.0;
    static final int W = 1280, H = 720;
    /** Gli elementi escono dalla vista al massimo di tanto (px). */
    private static final double MARGIN = 40.0;
    /** Attesa cosi' lunga che nei test senza folate non ne nascono. */
    static final Gusts NO_GUSTS = new Gusts(500, 600, 0.6, 1.6);
    private static final Element FLAKE = new Element("fiocco", "", 0xFFFFFFFF, 60, 300, 2, 5, 40, 400, 0, 0, 1, 1, false);

    public static void runAllTests() {
        Log.configure(LogLevel.OFF, Map.of(), null);
        try {
            testVisibleFollowsWind();
            testMovesWithWind();
            testWrapsInsideView();
            testZoomDoesNotShift();
            testCameraJump();
            testParallax();
            testStretchAlongMotion();
            testSpinsBothWays();
            testDeterministic();
            testNone();
            testNoGustWhenCalm();
            testGustCrosses();
            testWindFlipsDuringGust();
            testGustAddsElements();
        } finally {
            Log.configure(LogLevel.INFO, Map.of(), null);
        }
        System.out.println("TUTTI I TEST AMBIENTFIELD PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    static AmbientField field(Gusts g) {
        return new AmbientField(new ClimateDef("prova", List.of(FLAKE), g), W, H, 1.0, 7);
    }

    static AmbientField run(AmbientField a, double fWind, double fSeconds) {
        for (int i = 0; i < Math.round(fSeconds / DT); i++) a.step(DT, fWind, 1000, 500, 1);
        return a;
    }

    private static double[] xs(AmbientField a) {
        double[] x = new double[a.count()];
        for (int i = 0; i < x.length; i++) x[i] = a.x(i);
        return x;
    }

    private static void testVisibleFollowsWind() {
        int n0 = run(field(NO_GUSTS), 0, 10).visible(), n1 = run(field(NO_GUSTS), 0.5, 10).visible(), n2 = run(field(NO_GUSTS), -1, 10).visible();
        LogTest.assertTrue(n0 >= 45 && n0 <= 75, "senza vento circa 60: " + n0);
        LogTest.assertTrue(n1 > n0 * 1.3 && n2 > n1 * 1.2, "crescono col vento: " + n0 + ", " + n1 + ", " + n2);
        LogTest.assertTrue(n2 <= 300, "mai oltre il massimo");
    }

    private static void testMovesWithWind() {
        for (int s : new int[]{1, -1, 0}) {
            AmbientField a = run(field(NO_GUSTS), s, 10);
            double x = a.x(1), y = a.y(1);
            a.step(DT, s, 1000, 500, 1);
            double dx = a.x(1) - x, dy = a.y(1) - y;
            LogTest.assertTrue(Math.abs(dx) > W / 2.0 || (s == 0 ? Math.abs(dx) < 0.05 : dx * s > 1.0), "verso del vento " + s + ": " + dx);
            LogTest.assertTrue(Math.abs(dy) > H / 2.0 || dy > 0.1, "cade: " + dy);
        }
    }

    private static void testWrapsInsideView() {
        AmbientField a = run(field(NO_GUSTS), 1, 60);
        int[] nQuarter = new int[4];
        for (int i = 0; i < a.count(); i++) {
            assertInside(a, i);
            nQuarter[(a.x(i) < W / 2.0 ? 0 : 1) + (a.y(i) < H / 2.0 ? 0 : 2)]++;
        }
        for (int n : nQuarter) LogTest.assertTrue(n >= a.count() / 10, "sparsi su tutto lo schermo: " + n);
    }

    private static void assertInside(AmbientField a, int i) {
        LogTest.assertTrue(a.x(i) >= -MARGIN && a.x(i) <= W + MARGIN && a.y(i) >= -MARGIN && a.y(i) <= H + MARGIN,
                "dentro lo schermo: " + a.x(i) + ", " + a.y(i));
    }

    /** Lo zoom (rotella o incursione) non sposta e non dirada niente. */
    private static void testZoomDoesNotShift() {
        AmbientField a = field(NO_GUSTS), b = field(NO_GUSTS);
        LogTest.assertEquals(300, a.count(), "elementi creati");
        for (int i = 0; i < 240; i++) {
            a.step(DT, 0.5, 1000, 500, 1);
            b.step(DT, 0.5, 1000, 500, 1 - 0.67 * i / 240);
        }
        for (int i = 0; i < a.count(); i++) MathUtilsTest.assertNear(b.x(i), a.x(i), 1e-9, "x uguale a zoom diverso");
    }

    private static void testCameraJump() {
        AmbientField a = run(field(NO_GUSTS), 1, 1);
        a.step(DT, 1, 4000, -2500, 2);
        a.step(DT, 1, 0, 1080, 0.33);
        LogTest.assertEquals(300, a.count(), "tutti presenti");
        for (int i = 0; i < a.count(); i++) assertInside(a, i);
    }

    private static void testParallax() {
        AmbientField a = run(field(NO_GUSTS), 0, 1);
        double[] x = xs(a);
        a.step(DT, 0, 1010, 500, 1);
        double fFront = 0, fBack = 0;
        int nFront = 0, nBack = 0;
        for (int i = 0; i < x.length; i++) {
            double d = a.x(i) - x[i];
            if (Math.abs(d) > W / 2.0) continue;
            if (a.front(i)) {
                fFront += d;
                nFront++;
            } else {
                fBack += d;
                nBack++;
            }
        }
        LogTest.assertTrue(nFront > 0 && nBack > nFront, "pochi davanti, molti dietro");
        LogTest.assertTrue(fFront / nFront < fBack / nBack - 2 && fBack / nBack < -1, "davanti scorrono di piu'");
    }

    private static void testStretchAlongMotion() {
        AmbientField a = run(field(NO_GUSTS), 1, 10);
        double x = a.x(1), y = a.y(1);
        a.step(DT, 1, 1000, 500, 1);
        double fMotion = Math.atan2(a.y(1) - y, a.x(1) - x);
        LogTest.assertTrue(a.length(1) > 2, "allungato: " + a.length(1));
        MathUtilsTest.assertNear(a.angle(1), fMotion, Math.toRadians(5), "nel verso del moto");
        LogTest.assertTrue(run(field(NO_GUSTS), 0, 10).length(1) < 1.4, "senza vento quasi tondo");
    }

    /** In ciascuno strato circa meta' gira in un verso e meta' nell'altro. */
    private static void testSpinsBothWays() {
        Element mLeaf = new Element("foglia", "", 0xFFFFFFFF, 60, 300, 9, 15, 40, 380, 22, 0.5, 0, 1, false);
        AmbientField a = new AmbientField(new ClimateDef("prova", List.of(mLeaf), NO_GUSTS), W, H, 1.0, 7);
        double[] mBefore = new double[a.count()];
        for (int i = 0; i < mBefore.length; i++) mBefore[i] = a.angle(i);
        a.step(DT, 0, 1000, 500, 1);
        for (boolean bFront : new boolean[]{true, false}) {
            int nAll = 0, nRight = 0;
            for (int i = 0; i < a.count(); i++) {
                if (a.front(i) != bFront) continue;
                nAll++;
                if (Math.sin(a.angle(i) - mBefore[i]) > 0) nRight++;
            }
            LogTest.assertTrue(nRight > nAll * 0.4 && nRight < nAll * 0.6, "due versi, strato vicino " + bFront + ": " + nRight + " di " + nAll);
        }
    }

    private static void testDeterministic() {
        AmbientField a = run(field(NO_GUSTS), 0.7, 5), b = run(field(NO_GUSTS), 0.7, 5);
        LogTest.assertTrue(a.count() > 0 && java.util.Arrays.equals(xs(a), xs(b)), "stesso seed, stesse posizioni");
    }

    private static void testNone() {
        LogTest.assertEquals(0, run(new AmbientField(ClimateDef.NONE, W, H, 1, 1), 1, 1).count(), "nessun clima");
        AmbientField a = new AmbientField(new ClimateDef("prova", List.of(FLAKE), NO_GUSTS), W, H, 0, 1);
        LogTest.assertEquals(0, run(a, 1, 1).visible(), "intensita' 0");
    }

    private static final Gusts GUSTS = new Gusts(2, 3, 0.6, 1.6);

    private static Gust gust() {
        return new Gust(GUSTS, W, new Random(3));
    }

    /** Avanza finche' non nasce una folata. */
    private static void untilActive(Gust g, double fWind) {
        for (int i = 0; i < 4 / DT && !g.active(); i++) g.step(DT, fWind);
        LogTest.assertTrue(g.active(), "folata nata entro l'attesa massima");
    }

    /** Punto dello schermo dove soffia di piu'; NaN se da nessuna parte. */
    private static double peak(Gust g) {
        double fBest = 0, fAt = Double.NaN;
        for (int x = 0; x <= W; x += 10) {
            double k = g.strengthAt(x);
            LogTest.assertTrue(k >= 0 && k <= 1, "forza tra 0 e 1: " + k);
            if (k > fBest) {
                fBest = k;
                fAt = x;
            }
        }
        return fAt;
    }

    private static void testNoGustWhenCalm() {
        Gust g = gust();
        for (int i = 0; i < 120 / DT; i++) {
            g.step(DT, 0.1);
            LogTest.assertTrue(!g.active(), "poco vento: nessuna folata");
        }
    }

    /** Entra dal lato sopravento, attraversa lo schermo e finisce; al bordo entra con gradualita'. */
    private static void testGustCrosses() {
        for (int s : new int[]{1, -1}) {
            Gust g = gust();
            untilActive(g, s);
            LogTest.assertTrue(g.strengthAt(W / 2.0) < 0.01 && g.strengthAt(s > 0 ? 0 : W) < 0.1, "nasce fuori dallo schermo");
            double fFirst = Double.NaN, fLast = Double.NaN, t = 0;
            for (; g.active() && t < 10; t += DT) {
                double p = peak(g);
                if (Double.isNaN(fFirst)) fFirst = p;
                if (!Double.isNaN(p)) fLast = p;
                g.step(DT, s);
            }
            LogTest.assertTrue(t < 6, "finisce: " + t);
            LogTest.assertTrue(s * (fLast - fFirst) > W * 0.9, "attraversa nel verso del vento: " + fFirst + " -> " + fLast);
        }
    }

    /** Il vento gira a meta' folata: questa finisce nel suo verso, la prossima arriva dall'altro lato. */
    private static void testWindFlipsDuringGust() {
        Gust g = gust();
        untilActive(g, 1);
        for (int i = 0; i < 1 / DT; i++) g.step(DT, 1);
        double fBefore = peak(g);
        for (int i = 0; i < 0.3 / DT; i++) g.step(DT, -1);
        LogTest.assertTrue(peak(g) > fBefore, "non torna indietro");
        double t = 0;
        for (; g.active(); t += DT) g.step(DT, -1);
        LogTest.assertTrue(t < 6, "finisce comunque: " + t);
        untilActive(g, -1);
        for (int i = 0; i < 1 / DT; i++) g.step(DT, -1);
        LogTest.assertTrue(peak(g) > W / 2.0, "la nuova entra da destra");
        // Vento caduto a zero durante la folata: finisce lo stesso.
        for (t = 0; g.active() && t < 10; t += DT) g.step(DT, 0);
        LogTest.assertTrue(t < 7, "finisce anche senza vento: " + t);
    }

    private static void testGustAddsElements() {
        int nQuiet = run(field(NO_GUSTS), 1, 10).visible(), nMost = 0;
        AmbientField a = run(field(GUSTS), 1, 5);
        for (int i = 0; i < 10 / DT; i++) {
            a.step(DT, 1, 1000, 500, 1);
            nMost = Math.max(nMost, a.visible());
        }
        LogTest.assertTrue(nMost > nQuiet * 1.2, "piu' fitta: " + nQuiet + " -> " + nMost);
    }
}
