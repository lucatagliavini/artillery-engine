package tests;

import animation.Advance;
import animation.Animation;
import animation.AnimationException;
import animation.AnimationReader;
import animation.Cast;
import animation.Channel;
import animation.Contact;
import animation.Easing;
import animation.Face;
import animation.Inertia;
import animation.Look;
import animation.Key;
import animation.Quantity;
import animation.Support;
import animation.Value;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

/** Test della lettura delle animazioni: valori fedeli al file, file sbagliati rifiutati con un messaggio utile. */
public class AnimationReaderTest {

    static final String ANGLES = "{\"busto\": 1, \"testa\": 2, \"braccio_vicino\": 3, \"gomito_vicino\": 4, \"braccio_lontano\": 5, \"gomito_lontano\": 6,"
            + " \"coscia_vicina\": 7, \"ginocchio_vicino\": 8, \"coscia_lontana\": 9, \"ginocchio_lontano\": 10}";
    private static final String FEET = "\"appoggi\": [\"piede_vicino\", \"piede_lontano\"]";

    public static void runAllTests() throws Exception {
        testFull();
        testPoints();
        testRejected();
        testLineInMessage();
        testMissingFile();
        testCast();
        System.out.println("TUTTI I TEST ANIMATIONREADER PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    static Path write(Path mDir, String mId, String mText) throws IOException {
        return Files.writeString(mDir.resolve(mId + ".json"), mText);
    }

    private static Animation read(String mText) throws Exception {
        return AnimationReader.read(write(Files.createTempDirectory("animazioni"), "prova", mText));
    }

    private static String file(String mAdvance, String mSupport, String mMore, String mKeys) {
        return "{\"avanza\": \"" + mAdvance + "\", \"appoggio\": \"" + mSupport + "\"" + mMore + ", \"pose\": [" + mKeys + "]}";
    }

    private static void testFull() throws Exception {
        Animation a = read("""
                {
                  // un commento
                  "avanza": "tempo",
                  "appoggio": "piedi",
                  "pose": [
                    {"a": 0, "angoli": {
                        "busto": {"base": -2, "segue": [{"grandezza": "pendenza", "fattore": 0.5, "min": -10, "max": 20}]},
                        "testa": {"base": 1, "onde": [{"ampiezza": 1.5, "pulsazione": 2.4, "fase": 90, "forma": "mezza_onda",
                                 "scala": {"grandezza": "velocita", "da": 0, "a": 220, "valori": [0.25, 1]}}]},
                        "braccio_vicino": 4, "gomito_vicino": 14, "braccio_lontano": 6, "gomito_lontano": 14,
                        "coscia_vicina": -4, "ginocchio_vicino": 3, "coscia_lontana": 8, "ginocchio_lontano": 5}},
                    {"a": 1.5, "arrivo": "morbida", "come": "altra", "faccia": "JOY"}
                  ]
                }
                """);
        LogTest.assertEquals("prova", a.id(), "id dal nome del file");
        LogTest.assertEquals(Advance.tempo, a.advance(), "avanza");
        LogTest.assertEquals(Support.piedi, a.support(), "appoggio");
        Key k = a.keys().get(0);
        LogTest.assertEquals(Easing.lineare, k.easing(), "arrivo assente");
        LogTest.assertEquals(Face.NORMAL, k.face(), "faccia assente");
        LogTest.assertEquals(new Value(-2, List.of(), List.of(new Value.Follow(Quantity.pendenza, 0.5, -10, 20))), k.angles().get(Channel.busto), "segue");
        LogTest.assertEquals(new Value(1, List.of(new Value.Wave(1.5, 2.4, 90, true, new Value.Scale(Quantity.velocita, 0, 220, 0.25, 1))), List.of()),
                k.angles().get(Channel.testa), "onda");
        LogTest.assertEquals(-4.0, k.angles().get(Channel.coscia_vicina).base(), "numero semplice");
        LogTest.assertEquals(new Value(0, List.of(), List.of()), k.angles().get(Channel.respiro), "respiro assente = 0");
        Key l = a.keys().get(1);
        LogTest.assertTrue(l.at() == 1.5 && l.easing() == Easing.morbida && l.like().equals("altra") && l.face() == Face.JOY && l.angles() == null, "posa presa da un'altra");
    }

    private static void testPoints() throws Exception {
        Animation a = read(file("stato", "punti", ", \"durata\": 1.2, \"faccia\": \"SHOCKED\"",
                "{\"a\": 0, \"angoli\": " + ANGLES + ", \"appoggi\": [\"pancia\", \"mano_vicina\"], \"rotazione\": 90, \"pendenza\": 1, \"sposta\": 0.1, \"testa_specchiata\": true},"
                        + "{\"a\": 0.5, \"angoli\": " + ANGLES + ", \"altezza\": 0.2},"
                        + "{\"a\": 1, \"angoli\": " + ANGLES + ", " + FEET + ", \"voltati\": true, \"faccia\": \"NORMAL\"}"));
        LogTest.assertEquals(1.2, a.duration(), "durata");
        Key k = a.keys().get(0);
        LogTest.assertEquals(Set.of(Contact.pancia, Contact.mano_vicina), k.contacts(), "appoggi");
        LogTest.assertTrue(k.turn() == 90 && k.slope() == 1 && k.shift() == 0.1 && k.mirrorHead() && k.face() == Face.SHOCKED, "corpo");
        LogTest.assertEquals(0.2, a.keys().get(1).height(), "altezza");
        LogTest.assertTrue(a.turnAroundAt() == 1 && a.keys().get(2).turnAround() && a.keys().get(2).face() == Face.NORMAL, "si volta");
    }

    private static void rejected(String mWhat, String mText, String mExpected) throws Exception {
        try {
            read(mText);
        } catch (AnimationException e) {
            LogTest.assertTrue(e.getMessage().contains("prova.json"), mWhat + ": nome del file in " + e.getMessage());
            LogTest.assertTrue(e.getMessage().contains(mExpected), mWhat + ": '" + mExpected + "' in " + e.getMessage());
            return;
        }
        throw new AssertionError(mWhat + ": accettato");
    }

    private static void testRejected() throws Exception {
        String k = "{\"a\": 0, \"angoli\": " + ANGLES + "}", d = ", \"durata\": 1";
        rejected("chiave ignota", file("tempo", "piedi", ", \"velocita\": 2", k), "velocita");
        rejected("chiave ignota in una posa", file("tempo", "piedi", "", "{\"a\": 0, \"angolo\": 1, \"angoli\": " + ANGLES + "}"), "pose[0].angolo");
        rejected("angolo mancante", file("tempo", "piedi", "", k.replace("\"testa\": 2, ", "")), "testa");
        rejected("angolo ignoto", file("tempo", "piedi", "", k.replace("\"testa\": 2, ", "\"testa\": 2, \"naso\": 2, ")), "naso");
        rejected("NaN", file("tempo", "piedi", "", k.replace("\"testa\": 2", "\"testa\": NaN")), "");
        rejected("infinito", file("tempo", "piedi", "", k.replace("\"testa\": 2", "\"testa\": 1e999")), "testa");
        rejected("testo al posto di un numero", file("tempo", "piedi", "", k.replace("\"testa\": 2", "\"testa\": \"2\"")), "testa");
        rejected("a non crescente", file("tempo", "piedi", "", k + "," + k), "pose[1].a");
        rejected("stato oltre 1", file("stato", "piedi", "", k + "," + k.replace("\"a\": 0", "\"a\": 2")), "pose[1].a");
        rejected("pose vuoto", file("tempo", "piedi", "", ""), "pose");
        rejected("ne' angoli ne' come", file("tempo", "piedi", "", "{\"a\": 0}"), "angoli");
        rejected("angoli e come", file("tempo", "piedi", "", k.replace("\"a\": 0", "\"a\": 0, \"come\": \"x\"")), "come");
        rejected("come non valido", file("tempo", "piedi", "", "{\"a\": 0, \"come\": \"../x\"}"), "come");
        rejected("appoggio sconosciuto", file("tempo", "ginocchia", "", k), "ginocchia");
        rejected("punti senza durata", file("stato", "punti", "", k), "durata");
        rejected("durata zero", file("stato", "punti", ", \"durata\": 0", k), "durata");
        rejected("durata senza punti", file("tempo", "piedi", d, k), "durata");
        rejected("punti col tempo", file("tempo", "punti", d, k), "punti");
        rejected("appoggi senza punti", file("tempo", "piedi", "", k.replace("\"a\": 0", "\"a\": 0, " + FEET)), "appoggi");
        rejected("altezza con appoggi", file("stato", "punti", d, k.replace("\"a\": 0", "\"a\": 0, \"altezza\": 0.1, " + FEET)), "altezza");
        rejected("scala piatta", file("tempo", "piedi", "", k.replace("\"testa\": 2", "\"testa\": {\"base\": 0, \"onde\": [{\"ampiezza\": 1, \"pulsazione\": 1,"
                + " \"scala\": {\"grandezza\": \"velocita\", \"da\": 3, \"a\": 3, \"valori\": [0, 1]}}]}")), "scala");
        String mTurn = k.replace("\"a\": 0", "\"a\": 0, \"voltati\": true, " + FEET);
        rejected("si volta sulle mani", file("stato", "punti", d, mTurn.replace("piede_vicino", "mano_vicina")), "voltati");
        rejected("si volta e poi usa le mani", file("stato", "punti", d,
                mTurn + "," + k.replace("\"a\": 0", "\"a\": 1, \"appoggi\": [\"mano_vicina\"]")), "voltati");
        rejected("chiave ripetuta", file("tempo", "piedi", ", \"avanza\": \"stato\"", k), "avanza");
        rejected("troncato", file("tempo", "piedi", "", k).substring(0, 60), "");
    }

    private static void testLineInMessage() throws Exception {
        rejected("troncato", "{\n  \"avanza\": \"tempo\",\n  \"appoggio\": }", "riga 3");
    }

    private static void testMissingFile() throws Exception {
        try {
            AnimationReader.read(Files.createTempDirectory("animazioni").resolve("assente.json"));
        } catch (AnimationException e) {
            LogTest.assertTrue(e.getMessage().contains("assente.json"), "nome del file: " + e.getMessage());
            return;
        }
        throw new AssertionError("file assente accettato");
    }

    static final String CAST = """
            {"animazioni": {"fermo": "fermo", "cammino": "marcia", "abbassato": "abbassato", "carica_salto": "carica_salto",
              "salto": "salto", "colpito": "colpito", "volo": "volo", "volo_indietro": "volo_indietro", "disteso": "disteso"},
             "stacco_caduta": 0.2, "stacco_salto": 0.08, "atterraggio": {"durata": 0.24, "intensita": 0.7}, "ciclo_passo": 0.9, "durata_colpo": 0.1,
             "rialzi": {"mischia": "rialzo_scattante", "diretto": "rialzo_fatica", "esplosione": "rialzo_comico"}}
            """;

    private static void testCast() throws Exception {
        Path mDir = Files.createTempDirectory("animazioni");
        Cast c = AnimationReader.readCast(write(mDir, "personaggio", CAST));
        LogTest.assertEquals("marcia", c.animations().get("cammino"), "animazione del cammino");
        LogTest.assertTrue(c.fallTime() == 0.2 && c.jumpPushTime() == 0.08 && c.landingTime() == 0.24 && c.landingAmount() == 0.7 && c.stepCycle() == 0.9, "tempi");
        for (String mBad : List.of(CAST.replace("\"volo\": \"volo\", ", ""), CAST.replace("0.24", "0"), CAST.replace("0.9", "-1"), CAST.replace("\"mischia\"", "\"boh\""))) {
            try {
                AnimationReader.readCast(write(mDir, "personaggio", mBad));
            } catch (AnimationException e) {
                LogTest.assertTrue(e.getMessage().contains("personaggio.json"), "nome del file");
                continue;
            }
            throw new AssertionError("accettato: " + mBad);
        }
        testInertia(mDir);
        testLook(mDir);
    }

    private static void testLook(Path mDir) throws Exception {
        LogTest.assertEquals(Look.DEFAULT, AnimationReader.readCast(write(mDir, "personaggio", CAST)).look(), "blocco assente: riserva");
        String mGood = CAST.replace("\"rialzi\"", "\"sguardo\": {\"indietro\": 40, \"avanti\": 15}, \"rialzi\"");
        LogTest.assertEquals(new Look(40, 15), AnimationReader.readCast(write(mDir, "personaggio", mGood)).look(), "limiti del collo");
        for (String mBad : List.of(mGood.replace("40", "120"), mGood.replace("15}", "-1}"), mGood.replace(", \"avanti\": 15", ""))) {
            try {
                AnimationReader.readCast(write(mDir, "personaggio", mBad));
            } catch (AnimationException e) {
                LogTest.assertTrue(e.getMessage().contains("sguardo"), "nome del blocco: " + e.getMessage());
                continue;
            }
            throw new AssertionError("accettato: " + mBad);
        }
    }

    private static void testInertia(Path mDir) throws Exception {
        LogTest.assertEquals(Inertia.DEFAULT, AnimationReader.readCast(write(mDir, "personaggio", CAST)).inertia(), "blocco assente: riserva");
        String mSpring = "{\"prontezza\": 10, \"smorzamento\": 0.5}";
        String mGood = CAST.replace("\"rialzi\"", "\"inerzia\": {\"arti\": " + mSpring + ", \"giunture\": " + mSpring + ", \"tronco\": " + mSpring + ", \"a_terra\": " + mSpring
                + ", \"spinta\": 0.7, \"colpo_massimo\": 600, \"rotazione\": 0.2}, \"rialzi\"");
        Inertia i = AnimationReader.readCast(write(mDir, "personaggio", mGood)).inertia();
        LogTest.assertTrue(i.limbs().stiffness() == 10 && i.ground().damping() == 0.5 && i.push() == 0.7 && i.maxKick() == 600 && i.spin() == 0.2, "inerzia letta: " + i);
        for (String mBad : List.of(mGood.replace("\"rotazione\"", "\"rotazoine\""), mGood.replace("\"prontezza\": 10", "\"prontezza\": 400"))) {
            try {
                AnimationReader.readCast(write(mDir, "personaggio", mBad));
            } catch (AnimationException e) {
                LogTest.assertTrue(e.getMessage().contains("inerzia"), "dice dove: " + e.getMessage());
                continue;
            }
            throw new AssertionError("accettato: " + mBad);
        }
    }
}
