package tests;

import core.config.DamageRules;
import core.config.DamageRules.WeaponDamage;
import core.config.DamageRules.Zone;
import core.log.Log;
import core.log.LogLevel;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Map;
import java.util.stream.Stream;

/** Danni e moltiplicatori letti dai file, e riletti a gioco aperto. */
public class DamageRulesTest {

    private static final String GENERAL = "zone.head=1.5\nzone.body=1.0\nzone.legs=0.75\nzone.head.size=0.25\nzone.legs.size=0.44\n";

    public static void runAllTests() throws IOException {
        Log.configure(LogLevel.OFF, Map.of(), null);
        Path mDir = Files.createTempDirectory("danni");
        try {
            testRepositoryFiles();
            testZones();
            testWeaponOverrides(mDir.resolve("a"));
            testReload(mDir.resolve("b"));
            testMissingFile(mDir.resolve("c"));
        } finally {
            Log.configure(LogLevel.INFO, Map.of(), null);
            try (Stream<Path> l = Files.walk(mDir)) {
                for (Path p : l.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
            }
        }
        System.out.println("TUTTI I TEST DAMAGERULES PASSATI");
    }

    public static void main(String[] args) throws IOException {
        runAllTests();
    }

    private static DamageRules repository() {
        return DamageRules.load(Path.of("resources", "config"), Path.of("resources", "weapons"), null);
    }

    private static void testRepositoryFiles() {
        DamageRules r = repository();
        Map.of("spara_ticket", 25.0, "bug_critico", 45.0, "aggiornamento_forzato", 30.0, "reboot_del_capo", 60.0).forEach((mId, fBase) -> {
            WeaponDamage d = r.of(mId);
            LogTest.assertEquals(fBase, d.base(), mId);
            LogTest.assertEquals(1.5, d.factor(Zone.HEAD), mId + " testa");
            LogTest.assertEquals(1.0, d.factor(Zone.BODY), mId + " corpo");
            LogTest.assertEquals(0.75, d.factor(Zone.LEGS), mId + " gambe");
            LogTest.assertTrue(Double.isNaN(d.radius()), mId + ": raggio dell'esplosione");
        });
    }

    private static void testZones() {
        DamageRules r = repository();
        LogTest.assertEquals(Zone.HEAD, r.zoneAt(0.76), "testa");
        LogTest.assertEquals(Zone.BODY, r.zoneAt(0.74), "sotto la testa");
        LogTest.assertEquals(Zone.BODY, r.zoneAt(0.45), "sopra le gambe");
        LogTest.assertEquals(Zone.LEGS, r.zoneAt(0.43), "gambe");
        LogTest.assertEquals(Zone.BODY, r.zoneAt(Double.NaN), "sbalzato");
    }

    private static void testWeaponOverrides(Path mDir) throws IOException {
        write(mDir, GENERAL, "cecchino", "damage=40\ndamage.head=3\ndamage.radius=80\n");
        write(mDir, GENERAL, "pistola", "damage=10\n");
        DamageRules r = DamageRules.load(mDir, mDir.resolve("weapons"), null);
        LogTest.assertEquals(3.0, r.of("cecchino").head(), "testa del cecchino");
        LogTest.assertEquals(0.75, r.of("cecchino").legs(), "gambe: valore generale");
        LogTest.assertEquals(80.0, r.of("cecchino").radius(), "raggio proprio");
        LogTest.assertEquals(1.5, r.of("pistola").head(), "le altre armi non cambiano");
        LogTest.assertEquals(25.0, r.of("sconosciuta").base(), "arma sconosciuta");
        LogTest.assertEquals(1.5, r.of("sconosciuta").head(), "arma sconosciuta, testa");
    }

    private static void testReload(Path mDir) throws IOException {
        Path mWeapons = mDir.resolve("weapons");
        write(mDir, GENERAL, "x", "damage=40\ndamage.head=3\n");
        DamageRules a = DamageRules.load(mDir, mWeapons, null);
        write(mDir, GENERAL.replace("legs=0.75", "legs=0.5"), "x", "damage=50\ndamage.head=2\n");
        DamageRules b = DamageRules.load(mDir, mWeapons, a);
        LogTest.assertEquals(new WeaponDamage(50, 2, 1, 0.5, Double.NaN), b.of("x"), "valori nuovi");
        write(mDir, GENERAL.replace("legs=0.75", "legs=boh"), "x", "damage=abc\ndamage.head=-1\n");
        DamageRules c = DamageRules.load(mDir, mWeapons, b);
        LogTest.assertEquals(b.of("x"), c.of("x"), "valori sbagliati: restano quelli di prima");
        write(mDir, GENERAL, "x", "damage=50\n");
        LogTest.assertEquals(1.5, DamageRules.load(mDir, mWeapons, c).of("x").head(), "riga tolta: torna il valore generale");
    }

    private static void testMissingFile(Path mDir) {
        LogTest.assertEquals(1.5, DamageRules.load(mDir, mDir, null).of("x").head(), "senza file valgono i valori di riserva");
    }

    private static void write(Path mDir, String mGeneral, String mWeapon, String mText) throws IOException {
        Path mFolder = mDir.resolve("weapons").resolve(mWeapon);
        Files.createDirectories(mFolder);
        Files.writeString(mDir.resolve("damage.properties"), mGeneral);
        Files.writeString(mFolder.resolve("arma.properties"), mText);
    }
}
