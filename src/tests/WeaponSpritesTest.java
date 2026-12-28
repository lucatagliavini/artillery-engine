package tests;

import core.config.WeaponRules;
import core.debug.PngWriter;
import core.log.Log;
import core.log.LogLevel;
import game.weapon.PlaneDef;
import game.weapon.WeaponCategory;
import game.weapon.WeaponDef;
import game.weapon.WeaponParams;
import graphics.hud.WeaponHud;
import graphics.puppet.PuppetParts;
import graphics.puppet.PuppetParts.Sprite;
import graphics.weapon.WeaponSprites;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Test headless delle immagini delle armi: segnaposto, fotogrammi, misure, testi dell'HUD. */
public class WeaponSpritesTest {

    private static final double HEIGHT = 80;
    private static final int MAGENTA = 0xFFFF00FF;

    public static void runAllTests() throws Exception {
        Log.configure(LogLevel.OFF, Map.of(), null);
        testPlaceholder();
        testImages();
        testFlashFrames();
        testPlane();
        testHudText();
        testThrownLeavesHand();
        Log.configure(LogLevel.INFO, Map.of(), null);
        System.out.println("TUTTI I TEST WEAPONSPRITES PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    /** Arma lunga 26 px nel mondo, impugnatura (30, 60) e bocca (210, 40) nell'immagine. */
    private static WeaponDef weapon(Path mFolder, WeaponParams p, int nAmmo) {
        WeaponDef.Kind k = p instanceof WeaponParams.Direct ? WeaponDef.Kind.DIRECT : WeaponDef.Kind.THROWN;
        return new WeaponDef("prova", "Prova", WeaponCategory.ARMA, k, nAmmo, 26, 30, 60, 210, 40, "standard", 8, 300, false, false, p, mFolder);
    }

    private static WeaponDef rifle(Path mFolder) {
        return weapon(mFolder, new WeaponParams.Direct(2, 5, 2000), -1);
    }

    /** Foglio magenta con rettangoli {x0, y0, x1, y1, colore}. */
    private static void sheet(Path mFile, int w, int h, int[]... mRects) throws Exception {
        int[] p = new int[w * h];
        Arrays.fill(p, MAGENTA);
        for (int[] r : mRects) for (int y = r[1]; y < r[3]; y++) for (int x = r[0]; x < r[2]; x++) p[y * w + x] = r[4];
        PngWriter.write(mFile, w, h, p);
    }

    private static void testPlaceholder() throws Exception {
        WeaponSprites s = WeaponSprites.load(rifle(Files.createTempDirectory("arma")), HEIGHT);
        for (int i = 0; i < PuppetParts.LEVELS.length; i++) {
            Sprite a = s.arma(i);
            LogTest.assertTrue(a.pivotX() >= 0 && a.pivotX() <= a.texture().getWidth() && a.pivotY() >= 0 && a.pivotY() <= a.texture().getHeight(),
                    "impugnatura dentro i bordi, misura " + i);
            TerrainCollisionTest.near(26, (a.texture().getWidth() - 2) * a.scale(), 1.5, "lunga come da configurazione, misura " + i);
            LogTest.assertTrue(s.proiettile(i) != null, "proiettile provvisorio");
        }
        LogTest.assertTrue(s.sparo(0).isEmpty(), "senza sparo.png nessuna fiammata");
        LogTest.assertTrue(s.barrel() > 0, "bocca davanti all'impugnatura");
    }

    /** Disegno da x=10 a 230 (220 px = 26 px nel mondo): impugnatura e bocca seguono ritaglio e scala. */
    private static void testImages() throws Exception {
        Path mDir = Files.createTempDirectory("arma");
        sheet(mDir.resolve("arma.png"), 240, 100, new int[] {10, 20, 230, 70, 0xFF336699});
        sheet(mDir.resolve("proiettile.png"), 100, 100, new int[] {20, 20, 64, 64, 0xFFAA3311});
        WeaponSprites s = WeaponSprites.load(rifle(mDir), HEIGHT);
        double k = 26.0 / 220;
        TerrainCollisionTest.near(180 * k, s.barrel(), 1e-6, "dalla mano alla bocca");
        TerrainCollisionTest.near(-20 * k, s.muzzleY(), 1e-6, "la bocca sta piu' in alto");
        Sprite a = s.arma(4);
        TerrainCollisionTest.near(20 * k, (a.pivotX() - 1) * a.scale(), 1e-6, "impugnatura x dal bordo del disegno");
        TerrainCollisionTest.near(40 * k, (a.pivotY() - 1) * a.scale(), 1e-6, "impugnatura y");
        Sprite p = s.proiettile(4);
        TerrainCollisionTest.near(44 * k, (p.texture().getWidth() - 2) * p.scale(), 0.5, "proiettile nella stessa scala dell'arma");
        TerrainCollisionTest.near(p.texture().getWidth() / 2.0, p.pivotX(), 0.5, "gira attorno al centro");
    }

    private static void testFlashFrames() throws Exception {
        Path mDir = Files.createTempDirectory("arma");
        sheet(mDir.resolve("arma.png"), 240, 100, new int[] {10, 20, 230, 70, 0xFF336699});
        sheet(mDir.resolve("sparo.png"), 400, 100, new int[] {10, 40, 50, 60, 0xFFFFFF00}, new int[] {120, 20, 220, 80, 0xFFFF9900}, new int[] {300, 30, 360, 70, 0xFF999999});
        List<Sprite> l = WeaponSprites.load(rifle(mDir), HEIGHT).sparo(4);
        LogTest.assertEquals(3, l.size(), "tre fotogrammi");
        LogTest.assertTrue(l.get(0).texture().getWidth() < l.get(2).texture().getWidth() && l.get(2).texture().getWidth() < l.get(1).texture().getWidth(),
                "in ordine da sinistra");
        LogTest.assertEquals(1.0, l.get(1).pivotX(), "attaccati alla bocca dal lato sinistro");
    }

    private static void testPlane() {
        Sprite s = WeaponSprites.plane(Path.of("non_esiste"), new PlaneDef("aereo", 600, -40, 120), HEIGHT)[1];
        TerrainCollisionTest.near(120, (s.texture().getWidth() - 2) * s.scale(), 1.5, "aereo provvisorio della misura giusta");
    }

    /** La granata lascia la mano, il lanciatore (che ha la fiammata) e il fucile no. */
    private static void testThrownLeavesHand() throws Exception {
        Path mDir = Files.createTempDirectory("arma");
        WeaponParams mThrown = new WeaponParams.Thrown(900, 1.2, true);
        LogTest.assertTrue(WeaponSprites.load(weapon(mDir, mThrown, -1), HEIGHT).leavesHand(), "granata");
        LogTest.assertTrue(!WeaponSprites.load(rifle(mDir), HEIGHT).leavesHand(), "fucile");
        sheet(mDir.resolve("sparo.png"), 100, 100, new int[] {10, 40, 50, 60, 0xFFFFFF00});
        LogTest.assertTrue(!WeaponSprites.load(weapon(mDir, mThrown, -1), HEIGHT).leavesHand(), "lanciatore");
    }

    private static void testHudText() {
        WeaponDef d = rifle(Path.of("."));
        LogTest.assertEquals("Arma · Prova · ∞", WeaponHud.text(d, -1), "munizioni infinite");
        LogTest.assertEquals("Arma · Prova · 3", WeaponHud.text(d, 3), "munizioni contate");
        WeaponRules r = WeaponRules.defaults();
        LogTest.assertEquals("", WeaponHud.cheats(r), "nessun trucco");
        LogTest.assertEquals("TRUCCHI: munizioni ∞", WeaponHud.cheats(r.withCheats(true, false)), "munizioni");
        LogTest.assertEquals("TRUCCHI: munizioni ∞, tempo ∞", WeaponHud.cheats(r.withCheats(true, true)), "tutti e due");
    }
}
