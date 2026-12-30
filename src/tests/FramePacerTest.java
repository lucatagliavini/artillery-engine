package tests;

import core.FramePacer;

import java.util.function.IntToDoubleFunction;

/** Ritmo dei passi di simulazione: regolare con gli intervalli irregolari di JavaFX, e sempre vicino al tempo vero. */
public class FramePacerTest {

    private static final double STEP = 1.0 / 120.0;

    /** Passi minimi e massimi in un fotogramma dopo l'avvio, e scarto massimo dal tempo vero (s). */
    private record Run(int min, int max, double drift) {
    }

    public static void main(String[] args) {
        runAllTests();
    }

    public static void runAllTests() {
        testIrregularTimer();
        testSlowFrames();
        testOtherScreens();
        testStall();
        System.out.println("[FramePacerTest] OK");
    }

    /** Intervalli misurati: 15 fotogrammi da 15.6 ms, poi uno da 31 che riallinea. */
    private static void testIrregularTimer() {
        Run r = run(i -> i % 16 == 15 ? 0.0327 : 0.0156, 6000);
        LogTest.assertTrue(r.min() == 2 && r.max() == 2, "sempre due passi, non " + r);
        LogTest.assertTrue(r.drift() < 0.035, "vicino al tempo vero: " + r);
    }

    /** A 30 FPS stabili il gioco tiene la velocita' giusta, con passi uguali. */
    private static void testSlowFrames() {
        Run r = run(i -> 1.0 / 30.0, 3000);
        LogTest.assertTrue(r.min() >= 3 && r.max() <= 5, "30 FPS: " + r);
        LogTest.assertTrue(r.drift() < 0.035, "30 FPS, tempo vero: " + r);
    }

    private static void testOtherScreens() {
        for (int nHz : new int[] {50, 59, 75, 144}) {
            Run r = run(i -> 1.0 / nHz, 10000);
            LogTest.assertTrue(r.drift() < 0.035, nHz + " Hz, tempo vero: " + r);
            LogTest.assertTrue(r.max() - r.min() <= 1, nHz + " Hz, al massimo un passo di differenza: " + r);
        }
    }

    /** Dopo un blocco di 2 s il gioco non corre per recuperare. */
    private static void testStall() {
        FramePacer p = new FramePacer(STEP);
        for (int i = 0; i < 100; i++) p.steps(1.0 / 60.0);
        LogTest.assertTrue(p.steps(2.0) <= 4, "blocco");
        int n = 0;
        for (int i = 0; i < 60; i++) n += p.steps(1.0 / 60.0);
        LogTest.assertTrue(n <= 124, "dopo il blocco: " + n + " passi in un secondo");
    }

    private static Run run(IntToDoubleFunction mElapsed, int nFrames) {
        FramePacer p = new FramePacer(STEP);
        double fReal = 0, fGame = 0, fDrift = 0;
        int nMin = Integer.MAX_VALUE, nMax = 0;
        for (int i = 0; i < nFrames; i++) {
            int n = p.steps(mElapsed.applyAsDouble(i));
            fReal += mElapsed.applyAsDouble(i);
            fGame += n * STEP;
            fDrift = Math.max(fDrift, Math.abs(fReal - fGame));
            if (i < 100) continue;
            nMin = Math.min(nMin, n);
            nMax = Math.max(nMax, n);
        }
        return new Run(nMin, nMax, fDrift);
    }
}
