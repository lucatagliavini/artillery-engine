package tests;

import game.weapon.ScriptedWeapon;
import game.weapon.WeaponCommand;
import game.weapon.WeaponInput;

/** Test headless dei comandi delle armi: tasto centrale, rotella, sparo, e gli stessi da script. */
public class WeaponInputTest {

    private static final double DT = 1.0 / 120.0;

    public static void runAllTests() {
        testMiddleClick();
        testMiddleDrag();
        testWheel();
        testWheelWithCtrl();
        testFireHeld();
        testScriptFire();
        testScriptEvents();
        System.out.println("TUTTI I TEST WEAPONINPUT PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    /** Premuto e rilasciato fermo: categoria successiva, una volta sola, al rilascio. */
    private static void testMiddleClick() {
        WeaponInput w = new WeaponInput();
        LogTest.assertTrue(!w.step(false, true, 100, 100, 0, false).nextCategory(), "alla pressione niente");
        LogTest.assertTrue(!w.step(false, true, 102, 101, 0, false).nextCategory(), "tenuto: niente");
        LogTest.assertTrue(w.step(false, false, 103, 101, 0, false).nextCategory(), "al rilascio: categoria");
        LogTest.assertTrue(!w.step(false, false, 103, 101, 0, false).nextCategory(), "una volta sola");
    }

    /** Trascinato oltre 6 px: e' lo spostamento della camera, non un cambio di categoria. */
    private static void testMiddleDrag() {
        WeaponInput w = new WeaponInput();
        w.step(false, true, 100, 100, 0, false);
        w.step(false, true, 130, 100, 0, false);
        w.step(false, true, 101, 100, 0, false);
        LogTest.assertTrue(!w.step(false, false, 101, 100, 0, false).nextCategory(), "trascinato e tornato: niente");
    }

    private static void testWheel() {
        WeaponInput w = new WeaponInput();
        LogTest.assertEquals(1, w.step(false, false, 0, 0, -40, false).cycle(), "rotella giu': arma successiva");
        LogTest.assertEquals(-1, w.step(false, false, 0, 0, 40, false).cycle(), "rotella su: arma precedente");
        LogTest.assertEquals(0, w.step(false, false, 0, 0, 0, false).cycle(), "ferma");
    }

    private static void testWheelWithCtrl() {
        LogTest.assertEquals(0, new WeaponInput().step(false, false, 0, 0, -40, true).cycle(), "Ctrl + rotella = zoom di debug");
    }

    private static void testFireHeld() {
        WeaponInput w = new WeaponInput();
        LogTest.assertTrue(w.step(true, false, 0, 0, 0, false).fireHeld(), "spazio o click sinistro tenuto");
        LogTest.assertTrue(!w.step(false, false, 0, 0, 0, false).fireHeld(), "rilasciato");
    }

    /** fire 0.5: sparo tenuto per mezzo secondo, poi rilasciato. */
    private static void testScriptFire() {
        ScriptedWeapon s = new ScriptedWeapon();
        s.fire(0.5);
        int nHeld = 0;
        for (int i = 0; i < 120; i++) if (s.next(WeaponCommand.NONE, DT).fireHeld()) nHeld++;
        LogTest.assertTrue(Math.abs(nHeld - 60) <= 1, "tenuto per 0.5 s: " + nHeld);
        LogTest.assertTrue(s.next(WeaponCommand.NONE, DT) .equals(WeaponCommand.NONE), "poi niente");
        s.fire(0);
        LogTest.assertTrue(s.next(WeaponCommand.NONE, DT).fireHeld(), "fire 0: un solo step tenuto");
        LogTest.assertTrue(!s.next(WeaponCommand.NONE, DT).fireHeld(), "e rilasciato");
    }

    private static void testScriptEvents() {
        ScriptedWeapon s = new ScriptedWeapon();
        s.category();
        s.cycle(-1);
        WeaponCommand c = s.next(WeaponCommand.NONE, DT);
        LogTest.assertTrue(c.nextCategory(), "category");
        LogTest.assertEquals(-1, c.cycle(), "cycle -1");
        LogTest.assertEquals(WeaponCommand.NONE, s.next(WeaponCommand.NONE, DT), "un solo step");
    }
}
