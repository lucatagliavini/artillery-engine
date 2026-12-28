package tests;

import graphics.Texture;
import graphics.sprite.SpriteCutter;
import graphics.sprite.SpriteCutter.Cut;

import java.util.List;

/** Test headless del ritaglio comune degli sprite. */
public class SpriteCutterTest {

    private static final int MAGENTA = 0xFFFF00FF;
    private static final int INK = 0xFF2A4C7A;

    public static void runAllTests() {
        testPiecesInRow();
        testPiecesByRows();
        testTrimEmpty();
        testTrimBounds();
        testScaled();
        System.out.println("TUTTI I TEST SPRITECUTTER PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static Texture sheet(int w, int h) {
        Texture t = new Texture(w, h);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) t.setPixel(x, y, MAGENTA);
        return t;
    }

    private static void fill(Texture t, int x0, int y0, int w, int h) {
        for (int y = y0; y < y0 + h; y++) for (int x = x0; x < x0 + w; x++) t.setPixel(x, y, INK);
    }

    /** Tre pezzi su una riga (a quote diverse) e un pixel sporco: tre pezzi in ordine di x. */
    private static void testPiecesInRow() {
        Texture t = sheet(120, 40);
        fill(t, 5, 10, 10, 10);
        fill(t, 40, 14, 20, 8);
        fill(t, 90, 6, 12, 12);
        t.setPixel(70, 30, INK);
        List<Cut> l = SpriteCutter.pieces(t);
        LogTest.assertEquals(3, l.size(), "pezzi");
        int[] mX = {5, 40, 90}, mW = {10, 20, 12};
        for (int i = 0; i < 3; i++) {
            LogTest.assertEquals(mX[i], l.get(i).x(), "x del pezzo " + i);
            LogTest.assertEquals(mW[i], l.get(i).texture().getWidth(), "larghezza del pezzo " + i);
        }
        LogTest.assertEquals(14, l.get(1).y(), "y del secondo pezzo");
    }

    /** Due righe: prima tutta la riga alta, poi quella bassa, ognuna da sinistra. */
    private static void testPiecesByRows() {
        Texture t = sheet(120, 100);
        fill(t, 70, 2, 12, 12);
        fill(t, 10, 5, 12, 12);
        fill(t, 80, 62, 12, 12);
        fill(t, 20, 60, 12, 12);
        List<Cut> l = SpriteCutter.pieces(t);
        LogTest.assertEquals(4, l.size(), "pezzi su due righe");
        int[] mX = {10, 70, 20, 80};
        for (int i = 0; i < 4; i++) LogTest.assertEquals(mX[i], l.get(i).x(), "ordine " + i);
    }

    private static void testTrimEmpty() {
        LogTest.assertTrue(SpriteCutter.trim(sheet(50, 50), 0, 0, 50, 50) == null, "area tutta magenta");
        LogTest.assertTrue(SpriteCutter.pieces(sheet(50, 50)).isEmpty(), "foglio vuoto");
    }

    private static void testTrimBounds() {
        Texture t = sheet(60, 60);
        fill(t, 20, 25, 15, 10);
        Cut c = SpriteCutter.trim(t, 10, 10, 40, 40);
        LogTest.assertEquals(20, c.x(), "x nel foglio");
        LogTest.assertEquals(25, c.y(), "y nel foglio");
        LogTest.assertEquals(15, c.texture().getWidth(), "larghezza rifilata");
        LogTest.assertEquals(10, c.texture().getHeight(), "altezza rifilata");
        LogTest.assertEquals(255, c.texture().getPixel(5, 5) >>> 24, "pieno");
    }

    private static void testScaled() {
        Texture t = sheet(40, 40);
        fill(t, 0, 0, 40, 40);
        Texture s = SpriteCutter.scaled(SpriteCutter.trim(t, 0, 0, 40, 40).texture(), 0.5, 0.5);
        LogTest.assertEquals(22, s.getWidth(), "meta' + bordo di 1 px per lato");
    }
}
