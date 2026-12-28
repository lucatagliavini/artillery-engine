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
            testSelectCategory();
            testCycleAcrossCategories();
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
        LogTest.assertEquals(TICKET, a.selected(false, false), "si parte dalla prima categoria");
        LogTest.assertEquals(List.of(BUG), a.available(WeaponCategory.ESPLOSIVO, false, false), "esplosivi per tutti");
        LogTest.assertEquals(1, a.ammo(AIR), "una incursione");
        LogTest.assertEquals(-1, a.ammo(BUG), "granate infinite");
        LogTest.assertTrue(a.has(TICKET) && !a.has(REBOOT), "l'arma del capitano non e' della squadra");
    }

    private static void testSelectCategory() {
        TeamArsenal a = arsenal();
        a.selectCategory(WeaponCategory.INCURSIONE, false, false);
        LogTest.assertEquals(AIR, a.selected(false, false), "incursione");
        a.selectCategory(WeaponCategory.ESPLOSIVO, false, false);
        LogTest.assertEquals(BUG, a.selected(false, false), "esplosivo");
        a.selectCategory(WeaponCategory.ARMA, false, false);
        LogTest.assertEquals(TICKET, a.selected(false, false), "arma");
    }

    /** La rotella scorre tutte le armi, da una categoria all'altra. */
    private static void testCycleAcrossCategories() {
        TeamArsenal a = arsenal();
        a.cycle(1, false, false);
        LogTest.assertEquals(BUG, a.selected(false, false), "dall'arma all'esplosivo");
        a.cycle(1, false, false);
        LogTest.assertEquals(AIR, a.selected(false, false), "poi l'incursione");
        a.cycle(1, false, false);
        LogTest.assertEquals(TICKET, a.selected(false, false), "e si ricomincia");
        a.cycle(-1, false, false);
        LogTest.assertEquals(AIR, a.selected(false, false), "all'indietro");
    }

    private static void testCycleSingle() {
        TeamArsenal a = new TeamArsenal(List.of(TICKET), Optional.empty());
        a.cycle(1, false, false);
        LogTest.assertEquals(TICKET, a.selected(false, false), "un'arma sola: resta");
        a.cycle(-1, false, false);
        LogTest.assertEquals(TICKET, a.selected(false, false), "un'arma sola, all'indietro: resta");
    }

    private static void testCaptainWeapon() {
        TeamArsenal a = arsenal();
        LogTest.assertEquals(List.of(BUG, REBOOT), a.available(WeaponCategory.ESPLOSIVO, true, false), "nel turno del capitano");
        a.selectCategory(WeaponCategory.ESPLOSIVO, true, false);
        a.cycle(1, true, false);
        LogTest.assertEquals(REBOOT, a.selected(true, false), "capitano sceglie la sua arma");
        a.selectCategory(WeaponCategory.ESPLOSIVO, true, false);
        LogTest.assertEquals(REBOOT, a.selected(true, false), "categoria gia' in uso: l'arma resta");
        a.cycle(1, true, false);
        LogTest.assertEquals(AIR, a.selected(true, false), "dopo la sua c'e' l'incursione");
        a.cycle(-1, true, false);
        LogTest.assertEquals(REBOOT, a.selected(true, false), "all'indietro");
        LogTest.assertTrue(a.consume(REBOOT, false), "spara");
        LogTest.assertEquals(-1, a.ammo(REBOOT), "colpi infiniti del capitano");
    }

    /** Il capitano lascia la sua arma selezionata: il compagno dopo trova la prima della stessa categoria. */
    private static void testCaptainLeaves() {
        TeamArsenal a = arsenal();
        a.selectCategory(WeaponCategory.ESPLOSIVO, true, false);
        a.cycle(1, true, false);
        LogTest.assertEquals(BUG, a.selected(false, false), "un compagno non puo' usare l'arma del capitano");
    }

    private static void testEmptyCategorySkipped() {
        TeamArsenal a = arsenal();
        a.selectCategory(WeaponCategory.INCURSIONE, false, false);
        LogTest.assertTrue(a.consume(AIR, false), "incursione usata");
        LogTest.assertEquals(0, a.ammo(AIR), "finita");
        LogTest.assertTrue(!a.consume(AIR, false), "non si spara a zero");
        LogTest.assertEquals(TICKET, a.selected(false, false), "categoria vuota: si passa alla prossima");
        a.selectCategory(WeaponCategory.ESPLOSIVO, false, false);
        a.selectCategory(WeaponCategory.INCURSIONE, false, false);
        LogTest.assertEquals(BUG, a.selected(false, false), "categoria vuota: il tasto non fa niente");
        a.cycle(1, false, false);
        LogTest.assertEquals(TICKET, a.selected(false, false), "la rotella salta l'incursione vuota");
        LogTest.assertTrue(a.available(WeaponCategory.INCURSIONE, false, false).isEmpty(), "nessuna incursione disponibile");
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
        LogTest.assertEquals(List.of(AIR), b.available(WeaponCategory.INCURSIONE, false, false), "nella sua categoria");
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
        LogTest.assertTrue(a.selected(false, false) == null, "niente da sparare");
        a.selectCategory(WeaponCategory.INCURSIONE, false, false);
        a.cycle(1, false, false);
        LogTest.assertTrue(a.selected(false, false) == null, "e nessun errore");
    }

    /** Un'arma di squadra passata come arma del capitano viene rifiutata: niente colpi infiniti per tutti. */
    private static void testCaptainWeaponNotTeamWeapon() {
        TeamArsenal a = new TeamArsenal(CATALOG.defaults(WeaponRules.defaults()), Optional.of(BUG));
        LogTest.assertEquals(List.of(BUG), a.available(WeaponCategory.ESPLOSIVO, true, false), "una sola volta");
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
