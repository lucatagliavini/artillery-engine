package tests;

import animation.Animation;
import animation.AnimationLibrary;
import animation.Cast;
import animation.Channel;
import animation.Moment;
import core.Settings;
import core.log.Log;
import core.log.LogLevel;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Test della raccolta di animazioni: file del gioco validi, riserve per quelli sbagliati, ricarica. */
public class AnimationLibraryTest {

    private static final Moment ZERO = new Moment(0, 0, 0, 0, 0, 0, 0);

    public static void runAllTests() throws Exception {
        try {
            testShipped();
            testBrokenFile();
            testCircular();
            testReloadKeepsPrevious();
            testReloadWithBadReference();
            testMissingCast();
            testMissingFolder();
            testSituationWithPoints();
        } finally {
            Log.configure(LogLevel.INFO, Map.of(), null);
        }
        System.out.println("TUTTI I TEST ANIMATIONLIBRARY PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    @FunctionalInterface
    private interface Action {
        void run() throws Exception;
    }

    /** Righe WARN ed ERROR scritte durante l'azione. */
    static List<String> problems(Action a) throws Exception {
        Path mLogs = Files.createTempDirectory("animazioni-log");
        Log.configure(LogLevel.INFO, Map.of(), mLogs);
        a.run();
        Log.shutdown();
        return Files.readString(mLogs.resolve("engine.log")).lines().filter(r -> r.contains("[ERROR]") || r.contains("[WARN ]")).toList();
    }

    private static String still(int nBusto) {
        return "{\"avanza\": \"tempo\", \"appoggio\": \"piedi\", \"pose\": [{\"a\": 0, \"angoli\": "
                + AnimationReaderTest.ANGLES.replace("\"busto\": 1", "\"busto\": " + nBusto) + "}]}";
    }

    private static String like(String mId) {
        return "{\"avanza\": \"tempo\", \"appoggio\": \"piedi\", \"pose\": [{\"a\": 0, \"come\": \"" + mId + "\"}]}";
    }

    /** Cartella valida: ogni situazione ha il suo file, con busto = 10. */
    private static Path folder() throws IOException {
        Path d = Files.createTempDirectory("animazioni");
        for (String s : Cast.SITUATIONS) AnimationReaderTest.write(d, s, still(10));
        AnimationReaderTest.write(d, "personaggio", AnimationReaderTest.CAST.replace("marcia", "cammino"));
        return d;
    }

    private static double busto(AnimationLibrary a, String mId) {
        return a.sample(mId, ZERO).get(Channel.busto);
    }

    private static void testShipped() throws Exception {
        AnimationLibrary[] a = {null};
        LogTest.assertEquals(List.of(), problems(() -> a[0] = AnimationLibrary.load(Settings.ANIMATIONS_DIR)), "file del gioco senza problemi");
        for (String s : Cast.SITUATIONS) LogTest.assertTrue(a[0].has(s), "c'e' " + s);
        LogTest.assertEquals(Cast.DEFAULT, a[0].cast(), "stessi tempi scritti nel codice");
    }

    private static void testBrokenFile() throws Exception {
        Path d = folder();
        AnimationReaderTest.write(d, "cammino", still(10).replace("\"avanza\"", "\"boh\": 1, \"avanza\""));
        AnimationLibrary[] a = {null};
        List<String> l = problems(() -> a[0] = AnimationLibrary.load(d));
        LogTest.assertEquals(1, l.size(), "un solo problema: " + l);
        LogTest.assertTrue(l.get(0).contains("[ERROR]") && l.get(0).contains("cammino.json"), "ERROR col nome del file");
        LogTest.assertTrue(!a[0].has("cammino"), "non caricata");
        LogTest.assertEquals(0.0, busto(a[0], "cammino"), "riserva: in piedi, fermo");
        LogTest.assertEquals(10.0, busto(a[0], "fermo"), "gli altri funzionano");
    }

    private static void testCircular() throws Exception {
        Path d = folder();
        AnimationReaderTest.write(d, "a", like("b"));
        AnimationReaderTest.write(d, "b", like("a"));
        AnimationReaderTest.write(d, "c", like("non_esiste"));
        AnimationReaderTest.write(d, "e", like("fermo"));
        AnimationLibrary[] a = {null};
        List<String> l = problems(() -> a[0] = AnimationLibrary.load(d));
        LogTest.assertTrue(!l.isEmpty() && l.stream().allMatch(r -> r.contains("[ERROR]")), "ERROR: " + l);
        for (String s : List.of("a", "b", "c")) {
            LogTest.assertTrue(!a[0].has(s), s + " scartata");
            LogTest.assertEquals(0.0, busto(a[0], s), s + " in riserva");
        }
        LogTest.assertEquals(10.0, busto(a[0], "e"), "riferimento valido");
    }

    private static void testReloadKeepsPrevious() throws Exception {
        Path d = folder();
        AnimationLibrary a = AnimationLibrary.load(d);
        Animation mOld = a.get("fermo");
        AnimationReaderTest.write(d, "fermo", still(30).substring(0, 80));
        LogTest.assertEquals(1, problems(a::reload).size(), "file salvato a meta': un ERROR");
        LogTest.assertTrue(a.get("fermo") == mOld, "resta la versione di prima");
        AnimationReaderTest.write(d, "fermo", still(30));
        LogTest.assertEquals(List.of(), problems(a::reload), "corretto");
        LogTest.assertEquals(30.0, busto(a, "fermo"), "valori nuovi");
        Files.delete(d.resolve("fermo.json"));
        LogTest.assertEquals(1, problems(a::reload).size(), "file sparito: un ERROR");
        LogTest.assertEquals(30.0, busto(a, "fermo"), "resta la versione di prima");
        AnimationReaderTest.write(d, "personaggio", "{");
        Cast c = a.cast();
        problems(a::reload);
        LogTest.assertEquals(c, a.cast(), "anche per personaggio.json");
    }

    /** Un riferimento circolare introdotto con la ricarica riporta alla versione di prima. */
    private static void testReloadWithBadReference() throws Exception {
        Path d = folder();
        AnimationLibrary a = AnimationLibrary.load(d);
        AnimationReaderTest.write(d, "fermo", like("fermo"));
        LogTest.assertEquals(1, problems(a::reload).size(), "un ERROR");
        LogTest.assertEquals(10.0, busto(a, "fermo"), "resta la versione di prima");
    }

    private static void testMissingCast() throws Exception {
        Path d = folder();
        Files.delete(d.resolve("personaggio.json"));
        AnimationLibrary[] a = {null};
        List<String> l = problems(() -> a[0] = AnimationLibrary.load(d));
        LogTest.assertTrue(l.size() == 1 && l.get(0).contains("personaggio.json"), "un ERROR: " + l);
        LogTest.assertEquals(Cast.DEFAULT, a[0].cast(), "valori di riserva");
    }

    private static void testMissingFolder() throws Exception {
        AnimationLibrary[] a = {null};
        List<String> l = problems(() -> a[0] = AnimationLibrary.load(Path.of("non", "esiste")));
        LogTest.assertTrue(l.stream().anyMatch(r -> r.contains("[ERROR]")), "ERROR");
        LogTest.assertEquals(0.0, busto(a[0], "fermo"), "si gioca con la riserva");
    }

    /** L'appoggio a punti vale solo per i rialzi: come posa continua si usa la riserva. */
    private static void testSituationWithPoints() throws Exception {
        Path d = folder();
        AnimationReaderTest.write(d, "fermo", still(10).replace("tempo", "stato").replace("\"piedi\"", "\"punti\", \"durata\": 1"));
        AnimationLibrary[] a = {null};
        LogTest.assertEquals(1, problems(() -> a[0] = AnimationLibrary.load(d)).size(), "un ERROR");
        LogTest.assertEquals(0.0, a[0].of("fermo").sample(ZERO, a[0]::get).get(Channel.busto), "riserva");
        LogTest.assertEquals(10.0, a[0].of("cammino").sample(ZERO, a[0]::get).get(Channel.busto), "le altre situazioni");
    }
}
