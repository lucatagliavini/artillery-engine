package tests;

import core.config.ConfigLoader;
import core.config.RiseChoice;
import ecs.components.HitKind;
import core.Settings;
import core.config.CharacterSettings;
import core.config.CharacterSettings.SpawnMode;
import core.config.CharacterSheet;
import core.config.TeamSettings;
import core.log.Log;
import core.log.LogLevel;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Test headless di schede dei personaggi, squadre e valori base. */
public class CharacterConfigTest {

    public static void runAllTests() throws Exception {
        Log.configure(LogLevel.OFF, Map.of(), null);
        try {
            testDefaults();
            testScaled();
            testMissingSheetFile();
            testSheetValues();
            testInvalidStat();
            testRiseChoice();
            testMembers();
            testEmptyMembers();
            testRepositoryFiles();
        } finally {
            Settings.resetForTests();
            Log.configure(LogLevel.INFO, Map.of(), null);
        }
        System.out.println("TUTTI I TEST CHARACTERCONFIG PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    /** Scrive i file dati (nome, contenuto) in una cartella nuova e la carica; il livello di log resta spento. */
    private static void load(String... mFiles) throws Exception {
        Path mDir = Files.createTempDirectory("chartest");
        Files.writeString(mDir.resolve("game.properties"), "log.level=OFF\n");
        for (int i = 0; i < mFiles.length; i += 2) {
            Path mFile = mDir.resolve(mFiles[i]);
            Files.createDirectories(mFile.getParent());
            Files.writeString(mFile, mFiles[i + 1]);
        }
        Settings.load(mDir, null);
    }

    private static List<String> ids(TeamSettings mTeam) {
        return mTeam.members().stream().map(CharacterSheet::id).toList();
    }

    private static void testDefaults() throws Exception {
        load();
        LogTest.assertEquals(CharacterSettings.defaults(), Settings.character(), "valori base di default");
        LogTest.assertEquals(80.0, Settings.character().height(), "altezza");
        LogTest.assertEquals(SpawnMode.RANDOM, Settings.character().spawnMode(), "modalita' di caduta");
    }

    private static void testScaled() {
        double[][] mCases = {{3, 100}, {5, 130}, {1, 70}};
        for (double[] c : mCases) {
            double f = CharacterSheet.scaled(100, (int) c[0], 0.15);
            LogTest.assertTrue(Math.abs(f - c[1]) < 1e-9, "caratteristica " + c[0] + ": atteso " + c[1] + ", ottenuto " + f);
        }
    }

    private static void testMissingSheetFile() throws Exception {
        load("team1.properties", "members=ignoto\n");
        CharacterSheet c = Settings.teams().get(0).members().get(0);
        LogTest.assertEquals("ignoto", c.name(), "nome = id");
        LogTest.assertEquals(List.of(3, 3, 3, 3, 3, 3),
                List.of(c.health(), c.pace(), c.jump(), c.steady(), c.arm(), c.bulk()), "caratteristiche normali");
        LogTest.assertEquals(1.0, c.build(), "corporatura");
    }

    private static void testSheetValues() throws Exception {
        load("team2.properties", "name=Prova\ncolor=#112233\nmembers=x\n",
                "characters/x.properties", """
                        name=Tizio
                        head=h
                        top=sistemisti.1
                        bottom=classici.B
                        bottom.tone=-0.4
                        skin=#FF010203
                        build=1.2
                        stat.health=1
                        stat.pace=2
                        stat.jump=4
                        stat.steady=5
                        stat.arm=2
                        stat.bulk=1
                        """);
        LogTest.assertEquals(new CharacterSheet("x", "Tizio", "h", "sistemisti.1", "classici.B", -0.4, 0xFF010203, 1.2, 1, 2, 4, 5, 2, 1),
                Settings.teams().get(1).members().get(0), "scheda letta");
        LogTest.assertEquals("Prova", Settings.teams().get(1).name(), "nome della squadra");
        LogTest.assertEquals(0xFF112233, Settings.teams().get(1).color(), "colore della squadra");
    }

    /** Senza chiavi "rise" nessuna preferenza e nessun WARN; un nome non valido e' un ERROR e si ignora. */
    private static void testRiseChoice() throws Exception {
        Path mDir = Files.createTempDirectory("chartest");
        Path mFile = mDir.resolve("x.properties");
        Files.writeString(mFile, "rise=a\nrise.diretto=b\n");
        LogTest.assertEquals(new RiseChoice("a", Map.of(HitKind.DIRETTO, "b")), CharacterSheet.from("x", ConfigLoader.load(mFile)).rise(), "preferenze");
        CharacterSheet[] c = {null};
        Files.writeString(mFile, "name=X\n");
        List<String> l = AnimationLibraryTest.problems(() -> c[0] = CharacterSheet.from("x", ConfigLoader.load(mFile)));
        LogTest.assertEquals(RiseChoice.NONE, c[0].rise(), "nessuna preferenza");
        LogTest.assertTrue(l.stream().noneMatch(r -> r.contains("rise")), "nessun WARN: " + l);
        Files.writeString(mFile, "rise.esplosione=../x\n");
        l = AnimationLibraryTest.problems(() -> c[0] = CharacterSheet.from("x", ConfigLoader.load(mFile)));
        LogTest.assertEquals(RiseChoice.NONE, c[0].rise(), "nome non valido ignorato");
        LogTest.assertTrue(l.stream().anyMatch(r -> r.contains("[ERROR]") && r.contains("rise.esplosione")), "ERROR: " + l);
        Log.configure(LogLevel.OFF, Map.of(), null);
    }

    private static void testInvalidStat() throws Exception {
        load("team1.properties", "members=x\n", "characters/x.properties", "stat.pace=9\nstat.jump=0\n");
        CharacterSheet c = Settings.teams().get(0).members().get(0);
        LogTest.assertEquals(3, c.pace(), "oltre il massimo -> 3");
        LogTest.assertEquals(3, c.jump(), "sotto il minimo -> 3");
    }

    private static void testMembers() throws Exception {
        load("team1.properties", "members=a, b,,c\n");
        LogTest.assertEquals(List.of("a", "b", "c"), ids(Settings.teams().get(0)), "elenco con spazi e buchi");
    }

    private static void testEmptyMembers() throws Exception {
        load("team1.properties", "members= , \n");
        LogTest.assertEquals(List.of("team1_1", "team1_2", "team1_3", "team1_4"), ids(Settings.teams().get(0)), "elenco vuoto");
        LogTest.assertEquals(4, Settings.teams().get(1).members().size(), "file della squadra assente");
    }

    private static void testRepositoryFiles() {
        Settings.load(Settings.DEFAULT_CONFIG_DIR, null);
        Log.configure(LogLevel.OFF, Map.of(), null);
        CharacterSettings d = CharacterSettings.defaults(), s = Settings.character();
        LogTest.assertEquals(d, s.withFirstTurn(d.firstTurn()), "game.properties uguale ai default (tranne chi comincia)");
        LogTest.assertEquals("sistemista_1", s.firstTurn(), "comincia Marko");
        LogTest.assertEquals(2, Settings.teams().size(), "due squadre");
        Set<String> mIds = new HashSet<>();
        for (TeamSettings t : Settings.teams()) {
            LogTest.assertEquals(4, t.members().size(), "componenti di " + t.name());
            for (CharacterSheet c : t.members()) {
                LogTest.assertTrue(mIds.add(c.id()), "id ripetuto: " + c.id());
                LogTest.assertTrue(Files.isRegularFile(Settings.DEFAULT_CONFIG_DIR.resolve("characters").resolve(c.id() + ".properties")),
                        "scheda assente: " + c.id());
            }
        }
        LogTest.assertTrue(Settings.kits().has("top.sistemisti.1"), "pelle del sopra sistemisti.1");
    }
}
