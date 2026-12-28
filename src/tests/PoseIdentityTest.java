package tests;

import core.Settings;
import core.config.CharacterSheet;
import ecs.components.CharacterComponent;
import ecs.components.CharacterComponent.State;
import graphics.puppet.PuppetPose;

/** Le animazioni nei file danno le stesse pose delle formule che stavano nel codice. */
public class PoseIdentityTest {

    private static final double HEIGHT = 80;
    private static int nChecked;

    public static void runAllTests() {
        try {
            Settings.load(Settings.DEFAULT_CONFIG_DIR, null);
            testSameAsLegacy();
        } finally {
            Settings.resetForTests();
        }
        System.out.println("TUTTI I TEST POSEIDENTITY PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static CharacterComponent character(State s) {
        CharacterComponent c = new CharacterComponent(new CharacterSheet("t", "Test", "", "", "", 0, 0, 1.0, 3, 3, 3, 3, 3, 3), 0);
        c.enter(s);
        return c;
    }

    private static void check(CharacterComponent c, double vx, double vy, String mWhat) {
        for (double t = 0; t < 3; t += 0.37) {
            for (int nFacing : new int[] {1, -1}) {
                for (boolean bActive : new boolean[] {false, true}) {
                    c.nFacing = nFacing;
                    c.fAim = 0.4 - t;
                    same(LegacyPose.of(c, bActive, vx, vy, t, HEIGHT), PuppetPose.of(c, bActive, vx, vy, t, HEIGHT), mWhat + ", t=" + t);
                    nChecked++;
                }
            }
        }
    }

    private static void same(LegacyPose a, PuppetPose b, String mWhat) {
        double[] x = {a.lean(), a.head(), a.nearArm(), a.nearElbow(), a.farArm(), a.farElbow(), a.nearThigh(), a.nearKnee(), a.farThigh(), a.farKnee(),
                a.breath(), a.turn(), a.slope()};
        double[] y = {b.lean(), b.head(), b.nearArm(), b.nearElbow(), b.farArm(), b.farElbow(), b.nearThigh(), b.nearKnee(), b.farThigh(), b.farKnee(),
                b.breath(), b.turn(), b.slope()};
        for (int i = 0; i < x.length; i++) MathUtilsTest.assertNear(y[i], x[i], 1e-9, mWhat + ", valore " + i);
        LogTest.assertEquals(a.face(), b.face(), mWhat + ", faccia");
        LogTest.assertEquals(a.mirrorHead(), b.mirrorHead(), mWhat + ", testa specchiata");
    }

    private static void testSameAsLegacy() {
        nChecked = 0;
        check(character(State.GROUNDED), 0, 0, "fermo");
        CharacterComponent c = character(State.GROUNDED);
        c.bCrouched = true;
        check(c, 0, 0, "abbassato");
        c = character(State.GROUNDED);
        c.bWalking = true;
        for (double d = 0; d <= 80; d += 0.7) {
            c.fWalked = d;
            check(c, 70, 0, "cammino a " + d);
        }
        c = character(State.GROUNDED);
        for (double w = 0.05; w <= 1.1; w += 0.05) {
            c.fWindup = w;
            check(c, 0, 0, "caricamento " + w);
        }
        for (boolean bJumped : new boolean[] {false, true}) {
            c = character(State.AIRBORNE);
            c.bJumped = bJumped;
            for (double u = 0; u <= 0.3; u += 0.03) {
                c.fStateTime = u;
                for (double vy = -400; vy <= 400; vy += 50) check(c, 140, vy, "in aria da " + u + ", vy=" + vy);
            }
        }
        c = character(State.GROUNDED);
        c.bLanding = true;
        for (double u = 0; u <= 0.3; u += 0.02) {
            c.fStateTime = u;
            check(c, 0, 0, "atterraggio " + u);
        }
        c = character(State.BLOWN);
        for (double fTilt = -180; fTilt <= 180; fTilt += 36) {
            for (double fSpin = -900; fSpin <= 900; fSpin += 450) {
                for (double fLying = 0; fLying <= 1; fLying += 0.5) {
                    for (double v = 0; v <= 500; v += 125) {
                        c.fTilt = fTilt;
                        c.fTiltSpeed = fSpin;
                        c.fLying = fLying;
                        c.bTouched = fLying > 0;
                        c.fLieSlope = 25;
                        check(c, v, -v / 2, "sbalzato, inclinazione " + fTilt + ", rotazione " + fSpin);
                    }
                }
            }
        }
        c = character(State.GROUNDED);
        c.bRising = true;
        c.bTouched = true;
        c.fRiseFrom = 80;
        c.fRiseSlope = 20;
        for (double u = 0; u <= 1; u += 0.02) {
            c.fRise = u;
            c.fTilt = 80 * (1 - u);
            c.fLying = 1 - u;
            check(c, 0, 0, "si rialza " + u);
        }
        LogTest.assertTrue(nChecked > 10000, "pose confrontate: " + nChecked);
    }
}
