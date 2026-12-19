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
        testWheelSmooth();
        testWheelWithCtrl();
        testFireHeld();
        testFirePressedEdge();
        testClickSeparateFromSpace();
        testMerge();
        testScriptFire();
        testScriptEvents();
        System.out.println("TUTTI I TEST WEAPONINPUT PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static WeaponCommand idle(WeaponInput w) {
        return w.step(false, false, false, 0, 0, 0, false);
    }

    /** Premuto e rilasciato fermo: categoria successiva, una volta sola, al rilascio. */
    private static void testMiddleClick() {
        WeaponInput w = new WeaponInput();
        LogTest.assertTrue(!w.step(false, false, true, 100, 100, 0, false).nextCategory(), "alla pressione niente");
        LogTest.assertTrue(!w.step(false, false, true, 102, 101, 0, false).nextCategory(), "tenuto: niente");
        LogTest.assertTrue(w.step(false, false, false, 103, 101, 0, false).nextCategory(), "al rilascio: categoria");
        LogTest.assertTrue(!w.step(false, false, false, 103, 101, 0, false).nextCategory(), "una volta sola");
    }

    /** Trascinato oltre 6 px: e' lo spostamento della camera, non un cambio di categoria. */
    private static void testMiddleDrag() {
        WeaponInput w = new WeaponInput();
        w.step(false, false, true, 100, 100, 0, false);
        w.step(false, false, true, 130, 100, 0, false);
        w.step(false, false, true, 101, 100, 0, false);
        LogTest.assertTrue(!w.step(false, false, false, 101, 100, 0, false).nextCategory(), "trascinato e tornato: niente");
    }

    /** Uno scatto della rotella (40) = un'arma. */
    private static void testWheel() {
        WeaponInput w = new WeaponInput();
        LogTest.assertEquals(1, w.step(false, false, false, 0, 0, -40, false).cycle(), "rotella giu': arma successiva");
        LogTest.assertEquals(-1, w.step(false, false, false, 0, 0, 40, false).cycle(), "rotella su: arma precedente");
        LogTest.assertEquals(0, idle(w).cycle(), "ferma");
    }

    /** Rotella fluida o touchpad: piccoli passi si sommano fino a uno scatto, non un'arma per step. */
    private static void testWheelSmooth() {
        WeaponInput w = new WeaponInput();
        int nTotal = 0;
        for (int i = 0; i < 4; i++) nTotal += w.step(false, false, false, 0, 0, -10, false).cycle();
        LogTest.assertEquals(1, nTotal, "quattro passi da 10 = un'arma");
        LogTest.assertEquals(0, w.step(false, false, false, 0, 0, -10, false).cycle(), "il resto aspetta");
    }

    private static void testWheelWithCtrl() {
        LogTest.assertEquals(0, new WeaponInput().step(false, false, false, 0, 0, -40, true).cycle(), "Ctrl + rotella = zoom di debug");
    }

    private static void testFireHeld() {
        WeaponInput w = new WeaponInput();
        LogTest.assertTrue(w.step(true, false, false, 0, 0, 0, false).fireHeld(), "spazio tenuto");
        LogTest.assertTrue(!idle(w).fireHeld(), "rilasciato");
        LogTest.assertTrue(w.step(false, true, false, 0, 0, 0, false).fireHeld(), "click sinistro tenuto");
    }

    /** La pressione vale solo nello step in cui il tasto si abbassa: tenerlo non e' una nuova pressione. */
    private static void testFirePressedEdge() {
        WeaponInput w = new WeaponInput();
        LogTest.assertTrue(w.step(true, false, false, 0, 0, 0, false).firePressed(), "appena premuto");
        LogTest.assertTrue(!w.step(true, false, false, 0, 0, 0, false).firePressed(), "tenuto: non e' una nuova pressione");
        idle(w);
        LogTest.assertTrue(w.step(true, false, false, 0, 0, 0, false).firePressed(), "ripremuto");
    }

    /** L'incursione sceglie il punto col click sinistro: lo spazio non e' un click. */
    private static void testClickSeparateFromSpace() {
        WeaponInput w = new WeaponInput();
        WeaponCommand c = w.step(true, false, false, 0, 0, 0, false);
        LogTest.assertTrue(c.firePressed() && !c.clickPressed(), "spazio: sparo, non click");
        idle(w);
        c = w.step(false, true, false, 0, 0, 0, false);
        LogTest.assertTrue(c.firePressed() && c.clickPressed(), "click sinistro: sparo e click");
    }

    /** Gli eventi di un passo restano in attesa (fermo immagine) finche' non vengono usati. */
    private static void testMerge() {
        WeaponCommand mPending = new WeaponCommand(false, true, false, true, 1);
        WeaponCommand c = WeaponCommand.NONE.keepEvents(mPending);
        LogTest.assertTrue(c.firePressed() && c.nextCategory() && c.cycle() == 1, "eventi conservati");
        LogTest.assertTrue(!c.fireHeld(), "il tenuto e' quello attuale");
        LogTest.assertEquals(new WeaponCommand(true, false, false, false, 0), new WeaponCommand(true, true, true, true, -1).held(),
                "dopo lo step restano solo i tasti tenuti");
    }

    /** fire 0.5: sparo premuto e tenuto per mezzo secondo, poi rilasciato. */
    private static void testScriptFire() {
        ScriptedWeapon k = new ScriptedWeapon();
        k.click();
        LogTest.assertTrue(k.next(WeaponCommand.NONE, 0.01).clickPressed(), "click da script");
        LogTest.assertTrue(!k.next(WeaponCommand.NONE, 0.01).clickPressed(), "un solo step");
        ScriptedWeapon s = new ScriptedWeapon();
        s.fire(0.5);
        WeaponCommand c = s.next(WeaponCommand.NONE, DT);
        LogTest.assertTrue(c.firePressed() && c.fireHeld(), "primo step: premuto");
        int nHeld = 1;
        for (int i = 0; i < 120; i++) {
            c = s.next(WeaponCommand.NONE, DT);
            LogTest.assertTrue(!c.firePressed(), "una sola pressione");
            if (c.fireHeld()) nHeld++;
        }
        LogTest.assertTrue(Math.abs(nHeld - 60) <= 1, "tenuto per 0.5 s: " + nHeld);
        s.fire(0);
        c = s.next(WeaponCommand.NONE, DT);
        LogTest.assertTrue(c.firePressed() && c.fireHeld(), "fire 0: un solo step");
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
