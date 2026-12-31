package tests;

import core.config.TeamSettings;
import graphics.hud.EndScreen;
import graphics.hud.MatchHud;
import graphics.hud.MatchHud.Box;

import java.util.List;

/** Test headless della schermata di fine partita: testo e posto. */
public class EndScreenTest {

    public static void runAllTests() {
        testTitle();
        testBox();
        System.out.println("TUTTI I TEST ENDSCREEN PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static void testTitle() {
        List<TeamSettings> l = List.of(new TeamSettings("Mainframe", 0, List.of()), new TeamSettings("Sistemisti", 0, List.of()));
        LogTest.assertEquals("Vincono i Mainframe", EndScreen.title(l, 0), "prima squadra");
        LogTest.assertEquals("Vincono i Sistemisti", EndScreen.title(l, 1), "seconda squadra");
        LogTest.assertEquals("Pareggio", EndScreen.title(l, -1), "nessun vincitore");
    }

    /** Al centro, senza coprire squadre e orologio. */
    private static void testBox() {
        Box b = EndScreen.box(), r = MatchHud.row(0, 3), k = MatchHud.cheatsBox(true);
        LogTest.assertEquals(640.0, b.x() + b.w() / 2, "al centro in x");
        LogTest.assertEquals(360.0, b.y() + b.h() / 2, "al centro in y");
        LogTest.assertTrue(b.x() > r.x() + r.w() && b.x() + b.w() < MatchHud.row(1, 0).x(), "tra le colonne");
        LogTest.assertTrue(b.y() > k.y() + k.h(), "sotto orologio e trucchi");
    }
}
