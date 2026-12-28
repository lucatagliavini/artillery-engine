package tests;

import core.Settings;
import core.config.CharacterSheet;
import core.config.ConfigLoader;
import core.log.Log;
import core.log.LogLevel;
import graphics.Texture;
import graphics.puppet.PartSheet;
import graphics.puppet.PuppetParts;
import graphics.puppet.PuppetParts.Face;
import graphics.puppet.PuppetParts.Layer;
import graphics.puppet.PuppetParts.Part;
import graphics.puppet.PuppetParts.Sprite;
import resources.TextureLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Test headless del ritaglio dei fogli dei personaggi: fogli finti in memoria e fogli veri del repository. */
public class PartSheetTest {

    private static final int MAGENTA = 0xFFFF00FF;
    private static final int GRAY = 0xFFCBCBCB;
    private static final int GREEN = 0xFF4C8A3C;
    private static final int TEAM = 0xFF3F73C4;
    private static final int SKIN = 0xFFB97A50;
    private static final int TOP_LEVEL = PuppetParts.LEVELS.length - 1;

    public static void runAllTests() throws Exception {
        Log.configure(LogLevel.OFF, Map.of(), null);
        try {
            testKey();
            testKeyKeepsCrimson();
            testCut();
            testNoiseIgnored();
            testEmptyCell();
            testMissingSheet();
            testScaledToMold();
            testHeadScale();
            testFaces();
            testNeckPivot();
            testSkinOnlyWhereListed();
            testTeamColor();
            testFistFollowsForearm();
            testLayers();
            testNoLineAtWrist();
            testFarIsDarker();
            testLevels();
            testRepositorySheets();
            testCutUnchanged();
        } finally {
            TextureLoader.clearCache();
            Settings.resetForTests();
            Log.configure(LogLevel.INFO, Map.of(), null);
        }
        System.out.println("TUTTI I TEST PARTSHEET PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    // ---- fogli finti ----

    private static Texture blank() {
        Texture t = new Texture(1536, 1024);
        t.clear(MAGENTA);
        return t;
    }

    private static Texture rect(Texture t, int x0, int y0, int w, int h, int iColor) {
        for (int y = y0; y < y0 + h; y++) {
            for (int x = x0; x < x0 + w; x++) t.setPixel(x, y, iColor);
        }
        return t;
    }

    private static CharacterSheet sheet(String mHead, String mTop, String mBottom) {
        return new CharacterSheet("x", "x", mHead, mTop, mBottom, 0, SKIN, 1.0, 3, 3, 3, 3, 3, 3);
    }

    /** Fogli finti per nome; il manichino e' quello vero. */
    private static PuppetParts build(CharacterSheet c, Map<String, Texture> mSheets, String mKits) throws Exception {
        Path mFile = Files.createTempFile("kits", ".properties");
        Files.writeString(mFile, mKits);
        Map<String, Texture> mAll = new HashMap<>(mSheets);
        mAll.put(PuppetParts.MANNEQUIN, TextureLoader.loadCharacterSheet(PuppetParts.MANNEQUIN));
        return PuppetParts.build(c, TEAM, mAll::get, ConfigLoader.load(mFile));
    }

    // ---- misure ----

    private static int alpha(int p) {
        return p >>> 24;
    }

    /** Altezza in unita' dello scheletro: somma degli alpha della colonna piu' piena, precisa sotto il pixel. */
    private static double height(Sprite s) {
        Texture t = s.texture();
        double fBest = 0;
        for (int x = 0; x < t.getWidth(); x++) {
            double f = 0;
            for (int y = 0; y < t.getHeight(); y++) f += alpha(t.getPixel(x, y)) / 255.0;
            fBest = Math.max(fBest, f);
        }
        return fBest * s.scale();
    }

    /** Quota dei pixel opachi vicini al colore dato. */
    private static double share(Sprite s, int iColor) {
        int n = 0, nAll = 0;
        for (int p : s.texture().getPixels()) {
            if (alpha(p) < 250) continue;
            nAll++;
            if (near(p, iColor, 14)) n++;
        }
        return nAll == 0 ? 0 : (double) n / nAll;
    }

    private static boolean near(int p, int q, int nTolerance) {
        return Math.abs((p >> 16 & 255) - (q >> 16 & 255)) <= nTolerance
                && Math.abs((p >> 8 & 255) - (q >> 8 & 255)) <= nTolerance
                && Math.abs((p & 255) - (q & 255)) <= nTolerance;
    }

    private static void assertNear(double fExpected, double fActual, double fTolerance, String mWhat) {
        LogTest.assertTrue(Math.abs(fExpected - fActual) <= fTolerance,
                mWhat + ": atteso " + fExpected + ", ottenuto " + fActual);
    }

    private static void assertPremultiplied(Texture t, String mWhat) {
        for (int p : t.getPixels()) {
            int a = alpha(p);
            LogTest.assertTrue((p >> 16 & 255) <= a && (p >> 8 & 255) <= a && (p & 255) <= a,
                    mWhat + ": colore oltre l'alpha in " + Integer.toHexString(p));
        }
    }

    // ---- test ----

    private static void testKey() {
        Texture t = rect(blank(), 100, 100, 50, 60, GREEN);
        // Bordo sfumato a meta' tra verde e magenta.
        rect(t, 99, 100, 1, 60, 0xFFA5459D);
        Texture k = PartSheet.cut(t, 3, 2, 0, 0);
        LogTest.assertEquals(0, alpha(PartSheet.key(t, 0, 0, 512, 512).getPixel(10, 10)), "sfondo trasparente");
        LogTest.assertEquals(GREEN, k.getPixel(k.getWidth() / 2, k.getHeight() / 2), "colore pieno invariato");
        int iEdge = k.getPixel(0, 30);
        LogTest.assertTrue(alpha(iEdge) > 60 && alpha(iEdge) < 220, "bordo semitrasparente: " + alpha(iEdge));
        LogTest.assertTrue((iEdge & 255) <= (iEdge >> 8 & 255) + 12, "bordo senza alone viola");
        assertPremultiplied(k, "ritaglio");
    }

    /** Il cremisi delle scarpe ha un po' di "magenta": lontano dallo sfondo deve restare com'e'. */
    private static void testKeyKeepsCrimson() {
        int iCrimson = 0xFFA0102D;
        Texture t = rect(blank(), 100, 100, 80, 80, 0xFF4A2008);
        rect(t, 110, 110, 60, 60, iCrimson);
        Texture k = PartSheet.cut(t, 3, 2, 0, 0);
        LogTest.assertEquals(iCrimson, k.getPixel(40, 40), "cremisi invariato");
    }

    private static void testCut() {
        Texture t = rect(blank(), 512 + 30, 512 + 40, 70, 90, GREEN);
        Texture k = PartSheet.cut(t, 3, 2, 1, 1);
        LogTest.assertEquals(70, k.getWidth(), "larghezza ritagliata");
        LogTest.assertEquals(90, k.getHeight(), "altezza ritagliata");
        LogTest.assertTrue(PartSheet.cut(t, 3, 2, 0, 0) == null, "cella vuota = null");
    }

    /** Pochi pixel sporchi sullo sfondo non allargano il pezzo: spostavano la testa dal collo. */
    private static void testNoiseIgnored() {
        Texture t = rect(blank(), 100, 100, 70, 90, GREEN);
        rect(t, 0, 511, 1, 1, 0xFFE51EE5);
        rect(t, 400, 20, 5, 5, GREEN);
        Texture k = PartSheet.cut(t, 3, 2, 0, 0);
        LogTest.assertEquals(70, k.getWidth(), "larghezza senza rumore");
        LogTest.assertEquals(90, k.getHeight(), "altezza senza rumore");
        Texture mOnlyNoise = rect(blank(), 50, 50, 3, 3, GREEN);
        LogTest.assertTrue(PartSheet.cut(mOnlyNoise, 3, 2, 0, 0) == null, "solo rumore = cella vuota");
        // Espressione dolore di Fabry: stessa misura della normale (era 488 px per un pixel nell'angolo).
        Texture mFabry = TextureLoader.loadCharacterSheet("heads/consulente_1_6.png");
        LogTest.assertEquals(427, PartSheet.cut(mFabry, 3, 2, 0, 1).getHeight(), "altezza della testa con dolore");
    }

    private static void testEmptyCell() throws Exception {
        Texture mTop = rect(blank(), 100, 60, 300, 400, GREEN);
        PuppetParts p = build(sheet("", "finto.1", ""), Map.of("tops/finto.png", mTop), "");
        LogTest.assertTrue(share(p.get(Part.TORSO, false, TOP_LEVEL), GREEN) > 0.9, "busto dal foglio");
        LogTest.assertTrue(share(p.get(Part.UPPER_ARM, false, TOP_LEVEL), TEAM) > 0.4, "braccio col colore della squadra");
    }

    private static void testMissingSheet() throws Exception {
        for (CharacterSheet c : new CharacterSheet[] {sheet("", "", ""), sheet("no", "no.1", "no.A"), sheet("no", "storto", "no.Z")}) {
            PuppetParts p = build(c, Map.of(), "");
            for (Part mPart : Part.values()) {
                int iColor = (mPart == Part.HEAD) ? SKIN : TEAM;
                for (int n = 0; n <= TOP_LEVEL; n++) {
                    LogTest.assertTrue(p.get(mPart, false, n) != null && p.get(mPart, true, n) != null, mPart + " presente");
                }
                LogTest.assertTrue(share(p.get(mPart, false, TOP_LEVEL), iColor) > 0.3, mPart + " di ripiego colorato");
            }
        }
    }

    private static void testScaledToMold() throws Exception {
        Texture mSmall = rect(blank(), 100, 60, 250, 300, GREEN);
        Texture mBig = rect(blank(), 100, 60, 290, 348, GREEN);
        Map<String, Texture> mSheets = Map.of("tops/a.png", mSmall, "tops/b.png", mBig);
        for (int n = 0; n <= TOP_LEVEL; n++) {
            double fMold = height(build(sheet("", "", ""), mSheets, "").get(Part.TORSO, false, n));
            double a = height(build(sheet("", "a.1", ""), mSheets, "").get(Part.TORSO, false, n));
            double b = height(build(sheet("", "b.1", ""), mSheets, "").get(Part.TORSO, false, n));
            assertNear(1, b / a, 0.01, "16% piu' grande, stessa misura, livello " + n);
            assertNear(1, a / fMold, 0.02, "misura del manichino, livello " + n);
        }
    }

    private static void testHeadScale() throws Exception {
        Texture t = blank();
        for (int i = 0; i < 6; i++) rect(t, (i % 3) * 512 + 100, (i / 3) * 512 + 50, 300, i == 1 ? 380 : 400, GREEN);
        Map<String, Texture> mSheets = Map.of("heads/h.png", t);
        PuppetParts mFallback = build(sheet("", "", ""), mSheets, "");
        PuppetParts p = build(sheet("h", "", ""), mSheets, "");
        double fMold = height(mFallback.head(Face.NORMAL, TOP_LEVEL));
        double fHead = height(p.head(Face.NORMAL, TOP_LEVEL));
        assertNear(PuppetParts.HEAD_SCALE, fHead / fMold, 0.0082 * 2, "testa del foglio rispetto al manichino");
        assertNear(0.95, height(p.head(Face.SHOCKED, TOP_LEVEL)) / fHead, 0.01, "scala unica per le espressioni");
        assertNear(385, fMold, 6, "testa di ripiego a misura intera");
    }

    private static void testFaces() throws Exception {
        int[] iColors = {0xFF4C8A3C, 0xFFB08020, 0xFF2060A0, 0xFF808080, 0xFF903010, 0xFFE0D0B0};
        Texture mSix = blank();
        for (int i = 0; i < 6; i++) rect(mSix, (i % 3) * 512 + 100, (i / 3) * 512 + 50, 300, 400, iColors[i]);
        Texture mTwo = rect(rect(blank(), 150, 150, 450, 700, iColors[0]), 768 + 150, 150, 450, 700, iColors[1]);
        Map<String, Texture> mSheets = Map.of("heads/six.png", mSix, "heads/two.png", mTwo);
        PuppetParts a = build(sheet("six", "", ""), mSheets, "");
        PuppetParts b = build(sheet("two", "", ""), mSheets, "");
        for (Face f : Face.values()) {
            LogTest.assertTrue(share(a.head(f, TOP_LEVEL), iColors[f.ordinal()]) > 0.95, "3x2: " + f);
            LogTest.assertTrue(share(b.head(f, TOP_LEVEL), iColors[f == Face.SHOCKED ? 1 : 0]) > 0.95, "2x1: " + f);
        }
    }

    /** Capelli sporgenti da un lato non spostano il perno, che resta sul collo. */
    private static void testNeckPivot() throws Exception {
        Texture mPlain = rect(rect(blank(), 150, 50, 200, 300, GREEN), 200, 350, 100, 100, GREEN);
        Texture mHair = rect(rect(rect(blank(), 150, 50, 200, 300, GREEN), 200, 350, 100, 100, GREEN), 50, 50, 100, 250, GREEN);
        Map<String, Texture> mSheets = Map.of("heads/a.png", mPlain, "heads/b.png", mHair);
        Sprite a = build(sheet("a", "", ""), mSheets, "").head(Face.NORMAL, TOP_LEVEL);
        Sprite b = build(sheet("b", "", ""), mSheets, "").head(Face.NORMAL, TOP_LEVEL);
        double fHairWidth = 100 * 385 * PuppetParts.HEAD_SCALE / 400;
        assertNear(fHairWidth, (b.pivotX() - a.pivotX()) * a.scale(), 2, "perno sul collo");
        assertNear(a.pivotY(), b.pivotY(), 0.01, "altezza del perno");
    }

    /** Ombra di TEAM quanto quella del ciano chiave (140 su 181). */
    private static final int TEAM_SHADOW = 0xFF305997;

    /** Fogli elencati con "team": il ciano chiave diventa il colore della squadra, ombre e bordi compresi; il resto no. */
    private static void testTeamColor() throws Exception {
        int iKey = 0xFF19B5D6, iKeyShadow = 0xFF138CA6, iCream = 0xFFF2E6C9;
        Texture mTop = rect(rect(blank(), 100, 60, 300, 400, iKey), 100, 60, 100, 400, iCream);
        rect(mTop, 300, 60, 100, 400, iKeyShadow);
        Map<String, Texture> mSheets = Map.of("tops/t.png", mTop, "bottoms/b.png", rect(blank(), 100, 60, 150, 400, iKey));
        String mKits = "top.t.1=team\nbottom.b.A=team\n";
        Sprite s = build(sheet("", "t.1", ""), mSheets, mKits).get(Part.TORSO, false, TOP_LEVEL);
        LogTest.assertTrue(share(s, TEAM) > 0.25, "base col colore della squadra");
        LogTest.assertTrue(share(s, TEAM_SHADOW) > 0.25, "ombra della squadra");
        LogTest.assertTrue(share(s, iCream) > 0.25, "crema invariato");
        LogTest.assertTrue(share(build(sheet("", "t.1", ""), mSheets, "").get(Part.TORSO, false, TOP_LEVEL), iKey) > 0.25,
                "foglio non elencato invariato");
        assertPremultiplied(s.texture(), "colore della squadra");

        // I pantaloni sono piu' chiari o piu' scuri della maglia, secondo la scheda.
        double[] fLight = new double[3];
        for (int i = 0; i < 3; i++) {
            CharacterSheet c = new CharacterSheet("x", "x", "", "", "b.A", (i - 1) * 0.4, SKIN, 1.0, 3, 3, 3, 3, 3, 3);
            Texture t = build(c, mSheets, mKits).get(Part.THIGH, false, TOP_LEVEL).texture();
            fLight[i] = t.getPixel(t.getWidth() / 2, t.getHeight() / 2) >> 8 & 255;
        }
        LogTest.assertTrue(fLight[0] + 20 < fLight[1] && fLight[1] + 20 < fLight[2], "tono scuro < squadra < chiaro");
    }

    private static void testSkinOnlyWhereListed() throws Exception {
        Texture mTop = blank();
        for (int i = 0; i < 6; i++) rect(mTop, (i % 3) * 512 + 180, (i / 3) * 512 + 60, 140, 340, GRAY);
        Map<String, Texture> mSheets = Map.of("tops/t.png", mTop);
        String mKits = "top.t.1=upper, fore\n";
        PuppetParts a = build(sheet("", "t.1", ""), mSheets, mKits);
        PuppetParts b = build(sheet("", "t.2", ""), mSheets, mKits);
        LogTest.assertTrue(share(a.get(Part.FOREARM, false, TOP_LEVEL), SKIN) > 0.6, "avambraccio elencato = pelle");
        LogTest.assertTrue(share(a.get(Part.TORSO, false, TOP_LEVEL), GRAY) > 0.9, "busto non elencato = grigio");
        LogTest.assertTrue(share(b.get(Part.UPPER_ARM, false, TOP_LEVEL), GRAY) > 0.9, "completo non elencato = grigio");
        LogTest.assertTrue(share(b.get(Part.FOREARM, false, TOP_LEVEL), SKIN) > 0.1, "il pugno ha sempre la pelle");

        // Il riflesso di una manica nera e' un grigio scuro: non e' pelle.
        int iHighlight = 0xFF5A5F69;
        Texture mBlack = rect(blank(), 512 + 180, 60, 140, 340, iHighlight);
        PuppetParts d = build(sheet("", "t.1", ""), Map.of("tops/t.png", mBlack), mKits);
        LogTest.assertTrue(share(d.get(Part.UPPER_ARM, false, TOP_LEVEL), iHighlight) > 0.9, "riflesso del nero invariato");

        Settings.load(Settings.DEFAULT_CONFIG_DIR, null);
        Log.configure(LogLevel.OFF, Map.of(), null);
        PuppetParts c = PuppetParts.build(sheet("", "sistemisti.1", "classici.B"), TEAM);
        LogTest.assertTrue(share(c.get(Part.SHIN, false, TOP_LEVEL), 0xFFF2F2F2) > 0.1, "scarpa bianca ancora bianca");
        LogTest.assertTrue(share(c.get(Part.FOREARM, false, TOP_LEVEL), SKIN) > 0.4, "avambraccio dei sistemisti = pelle");
    }

    /** Braccio piu' sottile del manichino = pugno piu' piccolo in proporzione; piu' largo = pugno normale. */
    private static void testFistFollowsForearm() throws Exception {
        Map<String, Texture> mSheets = new HashMap<>();
        int[] nWidths = {139, 111, 170};
        for (int w : nWidths) mSheets.put("tops/w" + w + ".png", rect(blank(), 1024 + 180, 60, w, 311, GREEN));
        double[] fSkin = new double[nWidths.length];
        for (int i = 0; i < nWidths.length; i++) {
            Sprite s = build(sheet("", "w" + nWidths[i] + ".1", ""), mSheets, "").get(Part.FOREARM, false, TOP_LEVEL);
            for (int p : s.texture().getPixels()) if (alpha(p) > 250 && near(p, SKIN, 14)) fSkin[i]++;
        }
        assertNear(0.64, fSkin[1] / fSkin[0], 0.08, "area del pugno con avambraccio all'80%");
        assertNear(1, fSkin[2] / fSkin[0], 0.05, "pugno con avambraccio largo");
    }

    /** CORE: il pezzo senza contorno; OPEN: contorno che manca solo in alto, alla spalla. */
    private static void testLayers() throws Exception {
        int iInk = 0xFF4A2008;
        Texture mTop = rect(rect(blank(), 512 + 180, 60, 140, 400, iInk), 512 + 190, 70, 120, 380, GREEN);
        PuppetParts p = build(sheet("", "t.1", ""), Map.of("tops/t.png", mTop), "");
        Sprite mFull = p.get(Part.UPPER_ARM, false, TOP_LEVEL);
        Sprite mCore = p.get(Part.UPPER_ARM, Layer.CORE, false, TOP_LEVEL);
        Sprite mOpen = p.get(Part.UPPER_ARM, Layer.OPEN, false, TOP_LEVEL);
        LogTest.assertTrue(share(mFull, iInk) > 0.05, "intero col contorno");
        LogTest.assertTrue(share(mCore, iInk) == 0 && share(mCore, GREEN) > 0.95, "interno senza contorno");
        assertNear(mFull.pivotX(), mCore.pivotX(), 1e-9, "stesso perno");
        LogTest.assertEquals(mFull.texture().getHeight(), mCore.texture().getHeight(), "stessa misura");
        int h = mOpen.texture().getHeight(), x = mOpen.texture().getWidth() / 2;
        LogTest.assertTrue(alpha(mOpen.texture().getPixel(x, 1)) < 30, "spalla aperta");
        LogTest.assertTrue(near(mOpen.texture().getPixel(x, h - 3), iInk, 30), "contorno al gomito");
        assertPremultiplied(mCore.texture(), "interno");
        assertPremultiplied(mOpen.texture(), "spalla aperta");
    }

    /** Dal gomito al centro del pugno nessuna riga scura; il pugno ha comunque il contorno fuori. */
    private static void testNoLineAtWrist() throws Exception {
        Texture mTop = rect(blank(), 1024 + 180, 60, 139, 311, GRAY);
        Sprite s = build(sheet("", "t.1", ""), Map.of("tops/t.png", mTop), "top.t.1=fore").get(Part.FOREARM, false, TOP_LEVEL);
        int x = (int) (s.pivotX() - 2 / s.scale());
        int nFist = (int) (s.pivotY() + 186 / s.scale());
        for (int y = (int) s.pivotY(); y <= nFist; y++) {
            LogTest.assertTrue((s.texture().getPixel(x, y) >> 16 & 255) > 130, "riga scura al polso, y=" + y);
        }
        boolean bInk = false;
        for (int y = nFist; y < s.texture().getHeight(); y++) bInk |= near(s.texture().getPixel(x, y), 0xFF4A2008, 40) && alpha(s.texture().getPixel(x, y)) > 250;
        LogTest.assertTrue(bInk, "contorno sotto il pugno");
    }

    private static void testFarIsDarker() throws Exception {
        Texture mTop = rect(blank(), 1024 + 180, 60, 140, 340, 0xFFC8C864);
        PuppetParts p = build(sheet("", "t.1", ""), Map.of("tops/t.png", mTop), "");
        LogTest.assertTrue(share(p.get(Part.FOREARM, true, TOP_LEVEL), 0xFF94944E) > 0.4, "pezzo dietro scurito");
        LogTest.assertTrue(share(p.get(Part.FOREARM, false, TOP_LEVEL), 0xFFC8C864) > 0.4, "pezzo davanti invariato");
    }

    private static void testLevels() throws Exception {
        PuppetParts p = build(sheet("", "", ""), Map.of(), "");
        int[][] nCases = {{34, 68}, {68, 136}, {102, 204}, {136, 272}, {204, 408}, {400, 408}};
        for (int[] c : nCases) {
            LogTest.assertEquals(c[1], PuppetParts.LEVELS[p.levelFor(c[0])], "livello per " + c[0] + " px");
        }
        for (Part mPart : Part.values()) {
            for (int n = 0; n <= TOP_LEVEL; n++) {
                Sprite s = p.get(mPart, false, n);
                assertNear(PuppetParts.FIGURE_HEIGHT / PuppetParts.LEVELS[n], s.scale(), 1e-9, "scala del livello");
                Texture t = s.texture();
                assertPremultiplied(t, mPart + " livello " + n);
                for (int x = 0; x < t.getWidth(); x++) {
                    LogTest.assertTrue(alpha(t.getPixel(x, 0)) == 0 && alpha(t.getPixel(x, t.getHeight() - 1)) == 0, "bordo libero");
                }
                for (int y = 0; y < t.getHeight(); y++) {
                    LogTest.assertTrue(alpha(t.getPixel(0, y)) == 0 && alpha(t.getPixel(t.getWidth() - 1, y)) == 0, "bordo libero");
                }
            }
        }
    }

    private static void testRepositorySheets() {
        for (String mName : new String[] {"tops/sistemisti.png", "tops/consulenti.png", "tops/sistemiste.png", "tops/sistemiste_nero.png",
                "tops/casual.png", "tops/tecnici.png", "tops/eleganti.png", "tops/comodi.png", "tops/donna.png"}) {
            for (int i = 0; i < 6; i++) assertCell(mName, 3, 2, i);
        }
        for (String mName : new String[] {"bottoms/classici.png", "bottoms/femminili.png", "bottoms/femminili_nero.png",
                "bottoms/casual.png", "bottoms/eleganti.png"}) {
            for (int i = 0; i < 8; i++) assertCell(mName, 4, 2, i);
        }
        for (int i = 0; i < 2; i++) assertCell("heads/sistemista_1.png", 2, 1, i);
        for (String mName : new String[] {"heads/sistemista_1_6.png", "heads/consulente_1_6.png", "heads/sistemista_2.png",
                "heads/sistemista_3.png", "heads/sistemista_4.png"}) {
            LogTest.assertTrue(PuppetParts.hasSixFaces(TextureLoader.loadCharacterSheet(mName)), mName + " a sei facce");
            for (int i = 0; i < 6; i++) assertCell(mName, 3, 2, i);
        }
        LogTest.assertTrue(!PuppetParts.hasSixFaces(TextureLoader.loadCharacterSheet("heads/sistemista_1.png")), "due facce");
        LogTest.assertTrue(TextureLoader.loadCharacterSheet("heads/non_esiste.png") == null, "foglio assente = null");
    }

    /** La cella contiene un pezzo intero: abbastanza grande e senza toccare i bordi della cella. */
    private static void assertCell(String mName, int nCols, int nRows, int i) {
        Texture t = PartSheet.cut(TextureLoader.loadCharacterSheet(mName), nCols, nRows, i % nCols, i / nCols);
        LogTest.assertTrue(t != null, mName + " cella " + i + " piena");
        LogTest.assertTrue(t.getHeight() > 250 && t.getHeight() < 1024 / nRows && t.getWidth() < 1536 / nCols,
                mName + " cella " + i + ": " + t.getWidth() + "x" + t.getHeight());
    }

    /** Impronta dei pezzi ritagliati da fogli veri: il ritaglio non deve cambiare di un pixel (registrata prima di SpriteCutter). */
    private static void testCutUnchanged() {
        long nHash = 17;
        for (String mName : new String[] {"tops/sistemisti.png", "tops/mainframe_2.png", "heads/mainframe_3.png"}) {
            Texture t = TextureLoader.loadCharacterSheet(mName);
            for (int i = 0; i < 6; i++) {
                Texture c = PartSheet.cut(t, 3, 2, i % 3, i / 3);
                nHash = 31 * nHash + (c == null ? 0 : c.getWidth() * 7919L + c.getHeight() + java.util.Arrays.hashCode(c.getPixels()));
            }
        }
        Texture b = TextureLoader.loadCharacterSheet("bottoms/mainframe.png");
        for (int i = 0; i < 8; i++) {
            Texture c = PartSheet.cut(b, 4, 2, i % 4, i / 4);
            nHash = 31 * nHash + (c == null ? 0 : c.getWidth() * 7919L + c.getHeight() + java.util.Arrays.hashCode(c.getPixels()));
        }
        LogTest.assertEquals(CUT_HASH, nHash, "impronta del ritaglio");
    }

    private static final long CUT_HASH = 8039059753431468291L;
}
