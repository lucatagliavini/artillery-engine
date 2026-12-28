package tests;

import core.log.Log;
import core.log.LogLevel;
import effects.climate.ClimateDef;
import effects.climate.ClimateDef.Element;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Test headless dei climi letti da file. */
public class ClimateDefTest {

    static final Path ROOT = Path.of("resources", "climates");
    static final List<String> SHIPPED = List.of("neve", "sabbia", "cenere", "foglie", "polvere", "cristalli");

    public static void runAllTests() throws Exception {
        try {
            testShippedClimates();
            testEmbersRise();
            testMissingFolder();
            testBadValues();
            testBadId();
            testBadImageNames();
        } finally {
            Log.configure(LogLevel.INFO, Map.of(), null);
        }
        System.out.println("TUTTI I TEST CLIMATEDEF PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    /** Clima e righe WARN o ERROR scritte leggendolo. */
    private record Read(ClimateDef climate, List<String> problems) {
        long errors() {
            return this.problems.stream().filter(r -> r.contains("[ERROR]")).count();
        }
    }

    private static Read read(Path mRoot, String mId) throws Exception {
        Path mLogs = Files.createTempDirectory("clima-log");
        Log.configure(LogLevel.INFO, Map.of(), mLogs);
        ClimateDef d = ClimateDef.load(mRoot, mId);
        Log.shutdown();
        return new Read(d, Files.readString(mLogs.resolve("engine.log")).lines()
                .filter(r -> r.contains("[ERROR]") || r.contains("[WARN ]")).toList());
    }

    private static void testShippedClimates() throws Exception {
        for (String mId : SHIPPED) {
            Read r = read(ROOT, mId);
            LogTest.assertEquals(List.of(), r.problems(), mId + " senza WARN ne' ERROR");
            LogTest.assertEquals(mId, r.climate().id(), "id");
            int nCalm = r.climate().elements().stream().mapToInt(Element::calm).sum();
            int nStrong = r.climate().elements().stream().mapToInt(Element::strong).sum();
            LogTest.assertTrue(nCalm >= 40 && nCalm <= 80, mId + " senza vento: " + nCalm);
            LogTest.assertTrue(nStrong >= 200 && nStrong <= 300, mId + " col vento: " + nStrong);
        }
    }

    private static void testEmbersRise() throws Exception {
        LogTest.assertTrue(read(ROOT, "cenere").climate().elements().stream().anyMatch(e -> e.glow() && e.fall() < 0), "lapilli luminosi che salgono");
    }

    private static void testMissingFolder() throws Exception {
        Read r = read(ROOT, "tornado");
        LogTest.assertEquals(ClimateDef.NONE, r.climate(), "clima inesistente");
        LogTest.assertEquals(1L, r.errors(), "un ERROR");
        LogTest.assertEquals(List.of(), read(ROOT, "").problems(), "id vuoto: nessun clima, nessun avviso");
    }

    private static void testBadValues() throws Exception {
        Path d = Files.createTempDirectory("climi");
        Files.createDirectories(d.resolve("rotto"));
        Files.writeString(d.resolve("rotto").resolve("clima.properties"), """
                elements=a
                a.image=
                a.color=#FFFFFF
                a.count.calm=50
                a.count.strong=10
                a.size.min=6
                a.size.max=2
                a.fall=10
                a.wind=100
                a.sway=0
                a.spin=0
                a.stretch=0
                a.opacity=1
                a.glow=false
                gust.everyMin=5
                gust.everyMax=3
                gust.width=0.5
                gust.speed=1.5
                """);
        Read r = read(d, "rotto");
        Element e = r.climate().elements().get(0);
        LogTest.assertEquals(50, e.strong(), "strong non sotto calm");
        LogTest.assertEquals(6.0, e.sizeMax(), "massimo non sotto il minimo");
        LogTest.assertEquals(5.0, r.climate().gusts().everyMax(), "attesa massima non sotto la minima");
        LogTest.assertEquals(3L, r.errors(), "un ERROR per valore");
    }

    /** Un nome di immagine sbagliato non deve impedire l'avvio: ERROR e sfumatura generata. */
    private static void testBadImageNames() throws Exception {
        String mGood = Files.readString(ROOT.resolve("foglie").resolve("clima.properties"));
        LogTest.assertTrue(mGood.contains("verdi.image=foglie.png"), "clima di partenza");
        for (String mName : new String[]{"\"foglie.png\"", "foglie?.png", "../neve/foglie.png", "C:/foglie.png", ".."}) {
            Path d = Files.createTempDirectory("climi");
            Files.createDirectories(d.resolve("prova"));
            Files.writeString(d.resolve("prova").resolve("clima.properties"), mGood.replace("verdi.image=foglie.png", "verdi.image=" + mName));
            Read r = read(d, "prova");
            LogTest.assertEquals("", r.climate().elements().get(0).image(), "scartato: " + mName);
            LogTest.assertEquals("foglie.png", r.climate().elements().get(1).image(), "gli altri restano");
            LogTest.assertEquals(1L, r.errors(), "un ERROR: " + mName);
        }
    }

    private static void testBadId() throws Exception {
        Read r = read(ROOT, "../weapons");
        LogTest.assertEquals(ClimateDef.NONE, r.climate(), "fuori dalla cartella dei climi");
        LogTest.assertEquals(1L, r.errors(), "un ERROR");
    }
}
