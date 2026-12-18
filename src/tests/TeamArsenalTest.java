package tests;

import core.config.CharacterSheet;
import core.config.ConfigLoader;
import core.config.TeamSettings;
import core.config.WeaponRules;
import core.log.Log;
import core.log.LogLevel;
import game.weapon.TeamArsenal;
import game.weapon.WeaponCatalog;
import game.weapon.WeaponCategory;
import game.weapon.WeaponDef;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Test headless dell'inventario di squadra e dell'arma del capitano. */
public class TeamArsenalTest {

    private static final WeaponCatalog CATALOG = loadCatalog();
    private static final WeaponDef TICKET = CATALOG.get("spara_ticket").orElseThrow();
    private static final WeaponDef BUG = CATALOG.get("bug_critico").orElseThrow();
    private static final WeaponDef AIR = CATALOG.get("aggiornamento_forzato").orElseThrow();
    private static final WeaponDef REBOOT = CATALOG.get("reboot_del_capo").orElseThrow();

    public static void runAllTests() throws IOException {
        Log.configure(LogLevel.OFF, Map.of(), null);
        try {
            testStart();
            testNextCategory();
            testCycleSingle();
            testCaptainWeapon();
            testCaptainLeaves();
            testEmptyCategorySkipped();
            testCheat();
            testAdd();
            testGiveAll();
            testNothingLeft();
            testTeamCaptain();
            testCaptainWeaponNotTeamWeapon();
        } finally {
            Log.configure(LogLevel.INFO, Map.of(), null);
        }
        System.out.println("TUTTI I TEST TEAMARSENAL PASSATI");
    }

    public static void main(String[] args) throws IOException {
        runAllTests();
    }

    private static WeaponCatalog loadCatalog() {
        Log.configure(LogLevel.OFF, Map.of(), null);
        return WeaponCatalog.load(Path.of("resources", "weapons"));
    }

    private static TeamArsenal arsenal() {
        return new TeamArsenal(CATALOG.defaults(WeaponRules.defaults()), Optional.of(REBOOT));
    }

    private static void testStart() {
        TeamArsenal a = arsenal();
        LogTest.assertEquals(TICKET, a.selected(false), "si parte dalla prima categoria");
        LogTest.assertEquals(List.of(BUG), a.available(WeaponCategory.ESPLOSIVO, false), "esplosivi per tutti");
        LogTest.assertEquals(1, a.ammo(AIR), "una incursione");
        LogTest.assertEquals(-1, a.ammo(BUG), "granate infinite");
        LogTest.assertTrue(a.has(TICKET) && !a.has(REBOOT), "l'arma del capitano non e' della squadra");
    }

    private static void testNextCategory() {
        TeamArsenal a = arsenal();
        a.nextCategory(false);
        LogTest.assertEquals(BUG, a.selected(false), "esplosivo");
        a.nextCategory(false);
        LogTest.assertEquals(AIR, a.selected(false), "incursione");
        a.nextCategory(false);
        LogTest.assertEquals(TICKET, a.selected(false), "si torna all'arma");
    }

    private static void testCycleSingle() {
        TeamArsenal a = arsenal();
        a.cycle(1, false);
        LogTest.assertEquals(TICKET, a.selected(false), "un'arma sola: resta");
        a.cycle(-1, false);
        LogTest.assertEquals(TICKET, a.selected(false), "un'arma sola, all'indietro: resta");
    }

    private static void testCaptainWeapon() {
        TeamArsenal a = arsenal();
        LogTest.assertEquals(List.of(BUG, REBOOT), a.available(WeaponCategory.ESPLOSIVO, true), "nel turno del capitano");
        a.nextCategory(true);
        a.cycle(1, true);
        LogTest.assertEquals(REBOOT, a.selected(true), "capitano sceglie la sua arma");
        a.cycle(1, true);
        LogTest.assertEquals(BUG, a.selected(true), "la rotella gira in tondo");
        a.cycle(-1, true);
        LogTest.assertEquals(REBOOT, a.selected(true), "all'indietro");
        LogTest.assertTrue(a.consume(REBOOT, false), "spara");
        LogTest.assertEquals(-1, a.ammo(REBOOT), "colpi infiniti del capitano");
    }

    /** Il capitano lascia la sua arma selezionata: il compagno dopo trova la prima della stessa categoria. */
    private static void testCaptainLeaves() {
        TeamArsenal a = arsenal();
        a.nextCategory(true);
        a.cycle(1, true);
        LogTest.assertEquals(BUG, a.selected(false), "un compagno non puo' usare l'arma del capitano");
    }

    private static void testEmptyCategorySkipped() {
        TeamArsenal a = arsenal();
        a.nextCategory(false);
        a.nextCategory(false);
        LogTest.assertTrue(a.consume(AIR, false), "incursione usata");
        LogTest.assertEquals(0, a.ammo(AIR), "finita");
        LogTest.assertTrue(!a.consume(AIR, false), "non si spara a zero");
        LogTest.assertEquals(TICKET, a.selected(false), "categoria vuota: si passa alla prossima");
        a.nextCategory(false);
        LogTest.assertEquals(BUG, a.selected(false), "dall'arma all'esplosivo");
        a.nextCategory(false);
        LogTest.assertEquals(TICKET, a.selected(false), "l'incursione vuota si salta");
        LogTest.assertTrue(a.available(WeaponCategory.INCURSIONE, false).isEmpty(), "nessuna incursione disponibile");
    }

    private static void testCheat() {
        TeamArsenal a = arsenal();
        LogTest.assertTrue(a.consume(AIR, true), "col trucco");
        LogTest.assertEquals(1, a.ammo(AIR), "il trucco non consuma");
    }

    private static void testAdd() {
        TeamArsenal a = arsenal();
        a.add(BUG, 3);
        LogTest.assertEquals(-1, a.ammo(BUG), "infinite restano infinite");
        a.add(AIR, 2);
        LogTest.assertEquals(3, a.ammo(AIR), "munizioni sommate");
        TeamArsenal b = new TeamArsenal(List.of(TICKET), Optional.empty());
        b.add(AIR, 1);
        LogTest.assertTrue(b.has(AIR), "arma nuova");
        LogTest.assertEquals(List.of(AIR), b.available(WeaponCategory.INCURSIONE, false), "nella sua categoria");
    }

    private static void testGiveAll() {
        TeamArsenal a = new TeamArsenal(List.of(TICKET), Optional.empty());
        a.giveAll(CATALOG);
        LogTest.assertTrue(a.has(BUG) && a.has(AIR), "tutte le armi");
        LogTest.assertTrue(!a.has(REBOOT), "tranne quelle del capitano");
        LogTest.assertEquals(-1, a.ammo(AIR), "infinite");
    }

    private static void testNothingLeft() {
        TeamArsenal a = new TeamArsenal(List.of(AIR), Optional.empty());
        a.consume(AIR, false);
        LogTest.assertTrue(a.selected(false) == null, "niente da sparare");
        a.nextCategory(false);
        a.cycle(1, false);
        LogTest.assertTrue(a.selected(false) == null, "e nessun errore");
    }

    /** Un'arma di squadra passata come arma del capitano viene rifiutata: niente colpi infiniti per tutti. */
    private static void testCaptainWeaponNotTeamWeapon() {
        TeamArsenal a = new TeamArsenal(CATALOG.defaults(WeaponRules.defaults()), Optional.of(BUG));
        LogTest.assertEquals(List.of(BUG), a.available(WeaponCategory.ESPLOSIVO, true), "una sola volta");
        LogTest.assertTrue(a.consume(AIR, false), "incursione usata");
        TeamArsenal b = new TeamArsenal(List.of(TICKET), Optional.of(AIR));
        LogTest.assertEquals(0, b.ammo(AIR), "non diventa infinita");
    }

    private static void testTeamCaptain() throws IOException {
        Path d = Files.createTempDirectory("squadra");
        Files.writeString(d.resolve("t.properties"), "name=T\nmembers=a,b\ncaptain=b\ncaptain.weapon=reboot_del_capo\n");
        Files.writeString(d.resolve("u.properties"), "name=U\nmembers=a,b\ncaptain=zz\ncaptain.weapon=reboot_del_capo\n");
        CharacterSheet s = new CharacterSheet("x", "X", "", "", "", 0, 0, 1.0, 3, 3, 3, 3, 3, 3);
        TeamSettings t = TeamSettings.from("t", 0xFF000000, ConfigLoader.load(d.resolve("t.properties")), id -> s);
        LogTest.assertEquals("b", t.captain(), "capitano");
        LogTest.assertEquals("reboot_del_capo", t.captainWeapon(), "arma del capitano");
        TeamSettings u = TeamSettings.from("u", 0xFF000000, ConfigLoader.load(d.resolve("u.properties")), id -> s);
        LogTest.assertEquals("", u.captain(), "capitano che non e' della squadra");
        LogTest.assertEquals("", new TeamSettings("V", 0, List.of(s)).captain(), "senza capitano");
    }
}
