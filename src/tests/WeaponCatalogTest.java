package tests;

import core.config.ConfigLoader;
import core.config.WeaponRules;
import core.Settings;
import core.log.Log;
import core.log.LogLevel;
import game.weapon.PlaneDef;
import game.weapon.WeaponCatalog;
import game.weapon.WeaponCategory;
import game.weapon.WeaponDef;
import game.weapon.WeaponParams;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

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
            testIdentity();
            testParamsDefaults();
            testValuesLogged();
            testInvalidIds();
            testZeroRadius();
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
        LogTest.assertEquals(new WeaponParams.Direct(2, 5.0, 2000.0), f.params(), "parametri del fucile");
        LogTest.assertEquals(new WeaponParams.Thrown(900.0, 1.2, true), g.params(), "parametri della granata");
        LogTest.assertEquals(new WeaponParams.AirStrike(5, 40.0, new PlaneDef("aereo", 600, -40, 120)), c.get("aggiornamento_forzato").orElseThrow().params(), "parametri dell'incursione");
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
        WeaponRules r = new WeaponRules("spara_ticket", "manca", "aggiornamento_forzato", false, false, 8.0, 30.0);
        LogTest.assertEquals(2, c.defaults(r).size(), "default inesistente saltato");
        WeaponRules mWrong = new WeaponRules("bug_critico", "reboot_del_capo", "aggiornamento_forzato", false, false, 8.0, 30.0);
        LogTest.assertEquals(List.of("aggiornamento_forzato"), c.defaults(mWrong).stream().map(WeaponDef::id).toList(),
                "default di un'altra categoria o da capitano saltati");
        LogTest.assertEquals("reboot_del_capo", c.captainWeapon("reboot_del_capo").orElseThrow().id(), "arma del capitano");
        LogTest.assertTrue(c.captainWeapon("bug_critico").isEmpty(), "un'arma di squadra non e' da capitano");
        LogTest.assertTrue(c.captainWeapon("").isEmpty(), "nessuna arma");
        LogTest.assertTrue(c.captainWeapon("manca").isEmpty(), "arma inesistente");
    }

    /** game.properties uguale ai default del codice. */
    private static void testRulesFile() {
        WeaponRules r = WeaponRules.from(ConfigLoader.load(Path.of("resources", "config", "game.properties")));
        LogTest.assertEquals(WeaponRules.defaults(), r, "regole delle armi in game.properties");
        LogTest.assertEquals(8.0, r.settleTimeout(), "attesa massima");
        LogTest.assertEquals(30.0, r.turnTime(), "durata del turno");
        LogTest.assertTrue(r.withCheats(true, true).turnTime() == 30.0, "i trucchi non la cambiano");
    }

    private static void testBrokenFolders() throws IOException {
        Path mRoot = Files.createTempDirectory("armi");
        write(mRoot.resolve("buona"), "name=Buona\ncategory=ARMA\nbehavior=diretto\n");
        Files.createDirectories(mRoot.resolve("senza_file"));
        write(mRoot.resolve("tipo_strano"), "name=Strana\ncategory=ARMA\nbehavior=boh\n");
        write(mRoot.resolve("senza_categoria"), "name=Vuota\ncategory=\nbehavior=lanciato\n");
        Files.createDirectories(mRoot.resolve("esplosioni").resolve("standard"));
        WeaponCatalog[] mLoaded = {null};
        String mLog = logOf(() -> mLoaded[0] = WeaponCatalog.load(mRoot));
        WeaponCatalog c = mLoaded[0];
        for (String mId : List.of("senza_file", "tipo_strano", "senza_categoria")) {
            LogTest.assertTrue(errors(mLog).anyMatch(r -> r.contains("Arma '" + mId + "' saltata")), "ERROR per " + mId);
        }
        LogTest.assertEquals(3L, errors(mLog).count(), "solo questi ERROR");
        LogTest.assertEquals(List.of("buona"), c.all().stream().map(WeaponDef::id).toList(), "solo l'arma valida");
        LogTest.assertEquals(-1, c.get("buona").orElseThrow().ammo(), "munizioni di default infinite");
        LogTest.assertTrue(WeaponCatalog.load(mRoot.resolve("non_esiste")).all().isEmpty(), "cartella assente");
    }

    private static void testLabels() {
        LogTest.assertEquals("Arma", WeaponCategory.ARMA.label(), "etichetta");
        LogTest.assertEquals("Esplosivo", WeaponCategory.ESPLOSIVO.label(), "etichetta");
        LogTest.assertEquals("Incursione", WeaponCategory.INCURSIONE.label(), "etichetta");
    }

    /** Due caricamenti della stessa arma sono la stessa arma (conta l'id). */
    private static void testIdentity() {
        WeaponDef a = WeaponCatalog.load(ROOT).get("bug_critico").orElseThrow();
        WeaponDef b = WeaponCatalog.load(ROOT).get("bug_critico").orElseThrow();
        LogTest.assertEquals(a, b, "stessa arma");
        LogTest.assertEquals(a.hashCode(), b.hashCode(), "stesso hash");
    }

    /** Parametri del tipo mancanti o non validi: default, letti all'avvio. */
    private static void testParamsDefaults() throws IOException {
        Path mRoot = Files.createTempDirectory("armi");
        write(mRoot.resolve("l"), "name=L\ncategory=ESPLOSIVO\nbehavior=lanciato\nspeed.max=abc\n");
        write(mRoot.resolve("d"), "name=D\ncategory=ARMA\nbehavior=diretto\nshots=0\n");
        WeaponCatalog c = WeaponCatalog.load(mRoot);
        LogTest.assertEquals(new WeaponParams.Thrown(900.0, 1.2, true), c.get("l").orElseThrow().params(), "default del lanciato");
        LogTest.assertEquals(new WeaponParams.Direct(1, 5.0, 2000.0), c.get("d").orElseThrow().params(), "default del diretto");
    }

    /** Valori effettivi delle armi nel log di avvio (regola del progetto). */
    private static void testValuesLogged() throws IOException {
        Path mLogs = Files.createTempDirectory("log");
        try {
            Settings.load(Settings.DEFAULT_CONFIG_DIR, mLogs);
            String mLog = Files.readString(mLogs.resolve("engine.log"));
            LogTest.assertTrue(mLog.contains("config turn.settleTimeout = 8.0"), "regole delle armi nel log");
            LogTest.assertTrue(mLog.contains("config weapons.default.arma = spara_ticket"), "armi di default nel log");
            LogTest.assertTrue(mLog.contains("weapon bug_critico speed.max = 900.0"), "parametri dell'arma nel log");
            LogTest.assertTrue(mLog.contains("weapon reboot_del_capo captain.only = true"), "arma del capitano nel log");
        } finally {
            Settings.resetForTests();
            Log.configure(LogLevel.OFF, Map.of(), null);
        }
    }

    /** Id che non sono nomi di cartella: ERROR, default e il gioco parte (spec M4, sez. 6.2). */
    private static void testInvalidIds() throws IOException {
        Path mRoot = Files.createTempDirectory("armi");
        write(mRoot.resolve("a"), "name=A\ncategory=INCURSIONE\nbehavior=dal_cielo\nplane=a?b\n");
        write(mRoot.resolve("b"), "name=B\ncategory=ESPLOSIVO\nbehavior=lanciato\nexplosion=a?b\n");
        write(mRoot.resolve("c"), "name=C\ncategory=ESPLOSIVO\nbehavior=lanciato\nexplosion=../fuori\n");
        write(mRoot.resolve("d"), "name=D\ncategory=ESPLOSIVO\nbehavior=lanciato\nexplosion=\n");
        WeaponCatalog[] c = {null};
        String mLog = logOf(() -> c[0] = WeaponCatalog.load(mRoot));
        LogTest.assertEquals("aereo", ((WeaponParams.AirStrike) c[0].get("a").orElseThrow().params()).plane().id(), "velivolo di default");
        LogTest.assertEquals("standard", c[0].get("b").orElseThrow().explosion(), "esplosione di default");
        LogTest.assertEquals("standard", c[0].get("c").orElseThrow().explosion(), "niente percorsi");
        LogTest.assertEquals("", c[0].get("d").orElseThrow().explosion(), "vuoto = nessuna animazione");
        LogTest.assertEquals(3L, errors(mLog).count(), "un ERROR per ogni id non valido");
    }

    /** Un proiettile senza raggio sparirebbe senza esplodere; un colpo diretto puo' non bucare. */
    private static void testZeroRadius() throws IOException {
        Path mRoot = Files.createTempDirectory("armi");
        write(mRoot.resolve("l"), "name=L\ncategory=ESPLOSIVO\nbehavior=lanciato\nradius=0\n");
        write(mRoot.resolve("c"), "name=C\ncategory=INCURSIONE\nbehavior=dal_cielo\nradius=0\n");
        write(mRoot.resolve("d"), "name=D\ncategory=ARMA\nbehavior=diretto\nradius=0\n");
        WeaponCatalog c = WeaponCatalog.load(mRoot);
        LogTest.assertEquals(30.0, c.get("l").orElseThrow().radius(), "lanciato: default");
        LogTest.assertEquals(30.0, c.get("c").orElseThrow().radius(), "dal cielo: default");
        LogTest.assertEquals(0.0, c.get("d").orElseThrow().radius(), "diretto: nessun buco");
    }

    /** Righe scritte nel log durante l'azione; poi il log torna spento. */
    static String logOf(Runnable mAction) throws IOException {
        Path mLogs = Files.createTempDirectory("log");
        Log.configure(LogLevel.INFO, Map.of(), mLogs);
        try {
            mAction.run();
        } finally {
            Log.shutdown();
            Log.configure(LogLevel.OFF, Map.of(), null);
        }
        return Files.readString(mLogs.resolve("engine.log"));
    }

    static Stream<String> errors(String mLog) {
        return mLog.lines().filter(r -> r.contains("[ERROR]"));
    }

    private static void write(Path mDir, String mText) throws IOException {
        Files.createDirectories(mDir);
        Files.writeString(mDir.resolve("arma.properties"), mText);
    }
}
