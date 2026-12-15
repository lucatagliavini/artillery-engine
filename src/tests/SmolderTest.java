package tests;

import effects.ParticleSystem;
import effects.ParticleSystem.Kind;
import effects.Smolder;
import terrain.TerrainMask;
import water.WaterSurface;

import java.util.Random;

/** Test headless delle braci nei crateri. */
public class SmolderTest {

    private static final double DT = 1.0 / 120.0;

    public static void runAllTests() throws Exception {
        testIgniteOnCraterFloor();
        testEmbersStayOnCraterSurface();
        testNoIgnition();
        testExtinguish();
        testCapOnLivePoints();
        System.out.println("TUTTI I TEST SMOLDER PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    private static final class Scene {
        final TerrainMask m = new TerrainMask(800, 600);
        final ParticleSystem p = new ParticleSystem(2000, 1);
        final WaterSurface w;
        final Smolder s = new Smolder(2, 5.0, new Random(4));

        Scene(double fWaterY) throws Exception {
            TerrainCollisionTest.fill(this.m, 0, 300, 800, 600, TerrainMask.DIRT);
            this.w = new WaterSurface(800, fWaterY, WaterSurfaceTest.settings("water.ambientBubblesPerSecond=0\n"), DT);
        }

        int blast(double x, double y, double r) {
            this.m.carveCircle(x, y, r);
            return this.s.ignite(this.m, this.w, x, y, r);
        }

        void run(double fSeconds) {
            for (int i = 0; i < Math.round(fSeconds / DT); i++) {
                this.s.step(DT, this.p, this.m, this.w);
                this.p.step(DT, this.w, this.m, 900);
            }
        }
    }

    private static void testIgniteOnCraterFloor() throws Exception {
        Scene s = new Scene(580);
        int n = s.blast(400, 300, 40);
        LogTest.assertTrue(n == 1 || n == 2, "uno o due punti: " + n);
        LogTest.assertEquals(n, s.s.count(), "punti vivi");
        s.run(1);
        LogTest.assertTrue(s.p.count(Kind.WISP) > 0 && s.p.count(Kind.FLAME) > 0 && s.p.count(Kind.GLOW) > 0, "fumo, fiamme e alone");
        s.run(2.5);
        LogTest.assertTrue(s.p.count(Kind.WISP) > 0, "fuma ancora a 3.5 s");
        LogTest.assertEquals(0, s.p.count(Kind.FLAME), "fiamme finite oltre meta' durata");
    }

    /** Fiammelle e fumo nascono sulla superficie del cratere, mai dentro la roccia, anche sulle pareti inclinate. */
    private static void testEmbersStayOnCraterSurface() throws Exception {
        int nFlames = 0;
        for (int nCrater = 0; nCrater < 30; nCrater++) {
            Scene s = new Scene(580);
            Smolder mEmbers = new Smolder(2, 5.0, new Random(nCrater));
            double fRadius = nCrater % 2 == 0 ? 40 : 25;
            s.m.carveCircle(400, 400, fRadius);
            mEmbers.ignite(s.m, s.w, 400, 400, fRadius);
            for (int i = 0; i < 240; i++) {
                int nBefore = s.p.count();
                mEmbers.step(DT, s.p, s.m, s.w);
                for (int k = nBefore; k < s.p.count(); k++) {
                    if (s.p.kind(k) != Kind.FLAME && s.p.kind(k) != Kind.WISP) continue;
                    int x = (int) Math.floor(s.p.x(k)), y = (int) Math.floor(s.p.y(k));
                    LogTest.assertTrue(Math.hypot(s.p.x(k) - 400, s.p.y(k) - 400) < fRadius + 4, s.p.kind(k) + " lontana dal cratere " + nCrater);
                    LogTest.assertTrue(!s.m.isSolid(x, y - 1), s.p.kind(k) + " dentro la roccia in " + x + "," + y + ", cratere " + nCrater);
                    if (s.p.kind(k) == Kind.FLAME) {
                        LogTest.assertTrue(s.m.isSolid(x, y), "fiammella sospesa in " + x + "," + y + ", cratere " + nCrater);
                        nFlames++;
                    }
                }
                s.p.step(DT, s.w, s.m, 900);
            }
        }
        LogTest.assertTrue(nFlames > 300, "fiammelle controllate: " + nFlames);
    }

    private static void testNoIgnition() throws Exception {
        LogTest.assertEquals(0, new Scene(580).blast(400, 300, 8), "cratere piccolo");
        LogTest.assertEquals(0, new Scene(580).blast(400, 100, 40), "in aria libera");
        LogTest.assertEquals(0, new Scene(200).blast(400, 300, 40), "sotto il liquido");
        Scene s = new Scene(580);
        s.m.carveCircle(400, 300, 40);
        LogTest.assertEquals(0, new Smolder(0, 5, new Random(1)).ignite(s.m, s.w, 400, 300, 40), "nessun punto per cratere");
        LogTest.assertEquals(0, new Smolder(2, 0, new Random(1)).ignite(s.m, s.w, 400, 300, 40), "durata nulla");
        LogTest.assertEquals(0, s.s.ignite(s.m, s.w, Double.NaN, 300, 40), "centro non valido");
    }

    private static void testExtinguish() throws Exception {
        Scene mOld = new Scene(580);
        mOld.blast(400, 300, 40);
        mOld.run(5.1);
        LogTest.assertEquals(0, mOld.s.count(), "spento a fine durata");
        Scene mDug = new Scene(580);
        mDug.blast(400, 300, 40);
        mDug.m.carveCircle(400, 300, 80);
        mDug.run(2 * DT);
        LogTest.assertEquals(0, mDug.s.count(), "spento se il terreno sparisce");
        Scene mFlooded = new Scene(580);
        mFlooded.blast(400, 300, 40);
        mFlooded.w.setRestY(200);
        mFlooded.run(2 * DT);
        LogTest.assertEquals(0, mFlooded.s.count(), "spento se sommerso");
    }

    private static void testCapOnLivePoints() throws Exception {
        Scene s = new Scene(580);
        for (int i = 0; i < 40; i++) s.blast(50 + i * 17, 300, 30);
        LogTest.assertEquals(24, s.s.count(), "al massimo 24 punti vivi");
    }
}
