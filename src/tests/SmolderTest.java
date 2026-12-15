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
