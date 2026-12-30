package tests;

import animation.Advance;
import animation.Animation;
import animation.Channel;
import animation.Easing;
import animation.Face;
import animation.Frame;
import animation.Key;
import animation.Moment;
import animation.Quantity;
import animation.Support;
import animation.Value;
import animation.Value.Follow;
import animation.Value.Scale;
import animation.Value.Wave;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Test del calcolo delle animazioni: pose chiave, onde, grandezze, riferimenti. */
public class AnimationTest {

    private static final Moment ZERO = new Moment(0, 0, 0, 0, 0, 0, 0);

    public static void runAllTests() {
        testKeys();
        testWaves();
        testScaleAndFollow();
        testLike();
        testRoadWraps();
        testStateWavesUseElapsedTime();
        testTurn();
        System.out.println("TUTTI I TEST ANIMATION PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    /** Tutti gli angoli uguali a v. */
    static Map<Channel, Value> angles(Value v) {
        Map<Channel, Value> m = new EnumMap<>(Channel.class);
        for (Channel c : Channel.values()) m.put(c, v);
        return m;
    }

    static Key key(double fAt, Easing e, Value v) {
        return new Key(fAt, e, angles(v), null, Face.NORMAL, Set.of(), 0, 0, 0, 0, false, false);
    }

    private static Value fixed(double v) {
        return new Value(v, List.of(), List.of());
    }

    private static Animation animation(Advance a, Key... k) {
        return new Animation("prova", a, Support.nessuno, 0, List.of(k));
    }

    private static Moment progress(double u) {
        return new Moment(0, 0, u, 0, 0, 0, 0);
    }

    private static double busto(Animation a, Moment m) {
        return a.sample(m, mId -> null).get(Channel.busto);
    }

    private static void near(double fExpected, double fActual, double fTolerance, String mWhat) {
        MathUtilsTest.assertNear(fActual, fExpected, fTolerance, mWhat);
    }

    private static void testKeys() {
        double[] mExpected = {12.5, 11.5625, 13.8268};
        for (Easing e : Easing.values()) {
            Animation a = animation(Advance.stato, key(0.2, Easing.lineare, fixed(10)), key(0.6, e, fixed(20)));
            near(mExpected[e.ordinal()], busto(a, progress(0.3)), 1e-4, "un quarto della strada, " + e);
            near(10, busto(a, progress(0)), 0, "prima della prima posa");
            near(20, busto(a, progress(1)), 0, "dopo l'ultima");
        }
    }

    private static void testWaves() {
        Value v = new Value(3, List.of(new Wave(1.5, 2.4, 0, false, null)), List.of());
        near(3 + 1.5 * Math.sin(2.4 * 0.7), v.at(0.7, ZERO), 1e-12, "seno");
        Value h = new Value(8, List.of(new Wave(46, 1, 90, true, null)), List.of());
        near(8 + 46, h.at(0, ZERO), 1e-9, "mezza onda al massimo");
        near(8, h.at(Math.PI, ZERO), 1e-9, "mezza onda: niente parte negativa");
    }

    private static void testScaleAndFollow() {
        double[][] mCases = {{0, 0.25}, {110, 0.625}, {220, 1}, {500, 1}};
        Value v = new Value(0, List.of(new Wave(1, 0, 90, false, new Scale(Quantity.velocita, 0, 220, 0.25, 1))), List.of());
        for (double[] c : mCases) near(c[1], v.at(0, new Moment(0, 0, 0, c[0], 0, 0, 0)), 1e-12, "intensita' a " + c[0]);
        Value f = new Value(0, List.of(), List.of(new Follow(Quantity.rotazione, 0.06, -35, 35)));
        near(35, f.at(0, new Moment(0, 0, 0, 0, 0, 1000, 0)), 0, "limite");
        near(-6, f.at(0, new Moment(0, 0, 0, 0, 0, -100, 0)), 1e-12, "proporzionale");
        Value s = new Value(0, List.of(), List.of(new Follow(Quantity.pendenza, 1, -90, 90), new Follow(Quantity.velocita_verticale, 1, -900, 900)));
        near(25, s.at(0, new Moment(0, 0, 0, 0, 5, 0, 20)), 1e-12, "pendenza e velocita' verticale si sommano");
    }

    private static void testLike() {
        Animation b = animation(Advance.tempo, key(0, Easing.lineare, new Value(4, List.of(new Wave(2, 1, 0, false, null)), List.of())));
        Key mLike = new Key(0, Easing.lineare, null, "altra", null, Set.of(), 0, 0, 0, 0, false, false);
        Animation a = animation(Advance.stato, mLike, key(1, Easing.lineare, fixed(0)));
        Moment m = new Moment(0.9, 0, 0, 0, 0, 0, 0);
        Frame f = a.sample(m, mId -> mId.equals("altra") ? b : null);
        near(b.sample(m, mId -> null).get(Channel.testa), f.get(Channel.testa), 0, "stessa posa dell'altra");
        LogTest.assertEquals(Face.NORMAL, f.face(), "e stessa faccia");
    }

    private static void testRoadWraps() {
        Animation a = animation(Advance.strada, key(0, Easing.lineare, fixed(0)), key(0.5, Easing.lineare, fixed(20)));
        near(10, busto(a, new Moment(0, 0.25, 0, 0, 0, 0, 0)), 1e-9, "primo ciclo");
        near(10, busto(a, new Moment(0, 1.25, 0, 0, 0, 0, 0)), 1e-9, "secondo ciclo uguale");
        near(10, busto(a, new Moment(0, 0.75, 0, 0, 0, 0, 0)), 1e-9, "dall'ultima posa torna alla prima");
    }

    /** Chi si rialza ha un suo orologio: l'onda parte con l'animazione, non col tempo di gioco. */
    private static void testStateWavesUseElapsedTime() {
        Value v = new Value(0, List.of(new Wave(1, 1, 0, false, null)), List.of());
        Animation a = new Animation("prova", Advance.stato, Support.punti, 2, List.of(key(0, Easing.lineare, v)));
        near(Math.sin(1), busto(a, new Moment(77, 0, 0.5, 0, 0, 0, 0)), 1e-12, "un secondo dopo l'inizio");
    }

    private static void testTurn() {
        Key a = new Key(0, Easing.lineare, angles(fixed(0)), null, Face.SHOCKED, Set.of(), 90, 1, 0, 0, false, false);
        Key b = new Key(0.5, Easing.morbida, angles(fixed(0)), null, Face.NORMAL, Set.of(), 0, 0, 0, 0, false, true);
        Animation t = animation(Advance.stato, a, b);
        near(45, t.turnAt(0.25), 1e-9, "a meta' strada");
        near(0, t.turnAt(1), 0, "dopo l'ultima");
        near(0.5, t.turnAroundAt(), 0, "quando si volta");
        near(1, animation(Advance.stato, a).turnAroundAt(), 0, "se manca, alla fine");
    }
}
