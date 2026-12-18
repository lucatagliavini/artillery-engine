package tests;

import core.config.ConfigLoader;
import core.config.WeaponRules;
import core.log.Log;
import core.log.LogLevel;
import game.weapon.WeaponCatalog;
import game.weapon.WeaponCategory;
import game.weapon.WeaponDef;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Test headless delle armi descritte da file. */
public class WeaponCatalogTest {

    private static final Path ROOT = Path.of("resources", "weapons");

    public static void runAllTests() throws IOException {
        Log.configure(LogLevel.OFF, Map.of(), null);
        try {
            testRepositoryWeapons();
            testDefaults();
            testRulesFile();
            testBrokenFolders();
            testLabels();
        } finally {
            Log.configure(LogLevel.INFO, Map.of(), null);
        }
        System.out.println("TUTTI I TEST WEAPONCATALOG PASSATI");
    }

    public static void main(String[] args) throws IOException {
        runAllTests();
    }

    private static void testRepositoryWeapons() {
        WeaponCatalog c = WeaponCatalog.load(ROOT);
        LogTest.assertEquals(4, c.all().size(), "armi nel repository");
        WeaponDef g = c.get("bug_critico").orElseThrow();
        LogTest.assertEquals(WeaponDef.Kind.THROWN, g.kind(), "granata lanciata");
        LogTest.assertEquals(WeaponCategory.ESPLOSIVO, g.category(), "granata esplosivo");
        LogTest.assertEquals("Bug Critico", g.name(), "nome dal file");
        LogTest.assertTrue(g.watched(), "la granata si guarda");
        LogTest.assertEquals(40.0, g.radius(), "raggio granata");
        LogTest.assertEquals(-1, g.ammo(), "granata infinita");
        WeaponDef f = c.get("spara_ticket").orElseThrow();
        LogTest.assertEquals(WeaponDef.Kind.DIRECT, f.kind(), "fucile diretto");
        LogTest.assertTrue(!f.watched(), "il fucile non si guarda");
        LogTest.assertEquals(2, f.extra().getInt("shots", 1, 1, 10), "due colpi");
        WeaponDef a = c.get("aggiornamento_forzato").orElseThrow();
        LogTest.assertEquals(WeaponDef.Kind.AIR_STRIKE, a.kind(), "incursione dal cielo");
        LogTest.assertEquals(1, a.ammo(), "una incursione");
        LogTest.assertTrue(c.get("reboot_del_capo").orElseThrow().captainOnly(), "arma del capitano");
        LogTest.assertTrue(!g.captainOnly(), "granata per tutti");
        LogTest.assertTrue(c.get("non_esiste").isEmpty(), "id sconosciuto");
    }

    private static void testDefaults() {
        WeaponCatalog c = WeaponCatalog.load(ROOT);
        List<WeaponDef> d = c.defaults(WeaponRules.defaults());
        LogTest.assertEquals(List.of("spara_ticket", "bug_critico", "aggiornamento_forzato"), d.stream().map(WeaponDef::id).toList(), "armi di default");
        WeaponRules r = new WeaponRules("spara_ticket", "manca", "aggiornamento_forzato", false, false, 8.0);
        LogTest.assertEquals(2, c.defaults(r).size(), "default inesistente saltato");
    }

    /** game.properties uguale ai default del codice. */
    private static void testRulesFile() {
        WeaponRules r = WeaponRules.from(ConfigLoader.load(Path.of("resources", "config", "game.properties")));
        LogTest.assertEquals(WeaponRules.defaults(), r, "regole delle armi in game.properties");
        LogTest.assertEquals(8.0, r.settleTimeout(), "attesa massima");
    }

    private static void testBrokenFolders() throws IOException {
        Path mRoot = Files.createTempDirectory("armi");
        write(mRoot.resolve("buona"), "name=Buona\ncategory=ARMA\nbehavior=diretto\n");
        Files.createDirectories(mRoot.resolve("senza_file"));
        write(mRoot.resolve("tipo_strano"), "name=Strana\ncategory=ARMA\nbehavior=boh\n");
        write(mRoot.resolve("senza_categoria"), "name=Vuota\ncategory=\nbehavior=lanciato\n");
        Files.createDirectories(mRoot.resolve("esplosioni").resolve("standard"));
        WeaponCatalog c = WeaponCatalog.load(mRoot);
        LogTest.assertEquals(List.of("buona"), c.all().stream().map(WeaponDef::id).toList(), "solo l'arma valida");
        LogTest.assertEquals(-1, c.get("buona").orElseThrow().ammo(), "munizioni di default infinite");
        LogTest.assertTrue(WeaponCatalog.load(mRoot.resolve("non_esiste")).all().isEmpty(), "cartella assente");
    }

    private static void testLabels() {
        LogTest.assertEquals("Arma", WeaponCategory.ARMA.label(), "etichetta");
        LogTest.assertEquals("Esplosivo", WeaponCategory.ESPLOSIVO.label(), "etichetta");
        LogTest.assertEquals("Incursione", WeaponCategory.INCURSIONE.label(), "etichetta");
    }

    private static void write(Path mDir, String mText) throws IOException {
        Files.createDirectories(mDir);
        Files.writeString(mDir.resolve("arma.properties"), mText);
    }
}
