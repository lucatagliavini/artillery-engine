package tests;

import graphics.ui.UiDraw;
import graphics.ui.UiDraw.Run;
import graphics.ui.UiStyle;
import javafx.scene.text.Font;

import java.nio.file.Path;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** Test headless dello stile comune: testo spezzato attorno a ∞, nomi accorciati, font mancante. */
public class UiDrawTest {

    public static void runAllTests() throws Exception {
        testRuns();
        testFit();
        testMissingFont();
        testProjectFonts();
        System.out.println("TUTTI I TEST UIDRAW PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    private static void testRuns() {
        LogTest.assertEquals(List.of(new Run("Arma · ", false), new Run("∞", true)), UiDraw.runs("Arma · ∞"), "simbolo in fondo");
        LogTest.assertEquals(List.of(new Run("munizioni ", false), new Run("∞", true), new Run(", tempo ", false), new Run("∞", true)),
                UiDraw.runs("munizioni ∞, tempo ∞"), "due simboli");
        LogTest.assertEquals(List.of(new Run("Raf", false)), UiDraw.runs("Raf"), "senza simboli");
        LogTest.assertEquals(List.of(), UiDraw.runs(""), "vuoto");
    }

    private static void testFit() {
        ToDoubleFunction<String> mTenPerChar = s -> 10.0 * s.length();
        LogTest.assertEquals("Luigy", UiDraw.fit("Luigy", 100, mTenPerChar), "ci sta");
        LogTest.assertEquals("Massi…", UiDraw.fit("Massimiliano", 60, mTenPerChar), "accorciato");
        LogTest.assertEquals("", UiDraw.fit("Massimiliano", 5, mTenPerChar), "non ci sta nemmeno il segno");
    }

    private static void testMissingFont() throws Exception {
        Path mMissing = Path.of("resources", "fonts", "manca.ttf");
        String mLog = WeaponCatalogTest.logOf(() -> {
            for (int i = 0; i < 2; i++) LogTest.assertTrue(UiStyle.load(mMissing, 16) != null, "font di sistema");
        });
        LogTest.assertEquals(1L, WeaponCatalogTest.errors(mLog).count(), "un solo ERROR: " + mLog);
    }

    /** I tre font del gioco si caricano davvero e hanno la misura chiesta. */
    private static void testProjectFonts() {
        LogTest.assertEquals("Lilita One", UiStyle.text(16).getFamily(), "testi");
        LogTest.assertTrue(UiStyle.symbol(16).getFamily().startsWith("Baloo 2"), "simboli: " + UiStyle.symbol(16).getFamily());
        LogTest.assertTrue(UiStyle.clock(30).getFamily().startsWith("DSEG7"), "orologio: " + UiStyle.clock(30).getFamily());
        Font f = UiStyle.text(20);
        LogTest.assertTrue(f == UiStyle.text(20) && f.getSize() == 20, "stessa misura: stesso font");
    }
}
