package tests;

import animation.AnimationLibrary;
import core.Settings;
import core.config.CharacterSheet;
import core.config.ConfigLoader;
import core.config.RiseChoice;
import core.config.TeamSettings;
import core.log.Log;
import core.log.LogLevel;
import ecs.components.CharacterComponent;
import ecs.components.HitKind;
import game.character.RiseRules;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Test della scelta del modo di rialzarsi: scheda per tipo di colpo, scheda per tutti, regola generale. */
public class RiseRulesTest {

    public static void runAllTests() throws Exception {
        try {
            Settings.load(Settings.DEFAULT_CONFIG_DIR, null);
            testPrecedence();
            testNotLying();
            testUnknownIsSkipped();
            testCheck();
            testForce();
            testShippedSheets();
            testNothingUsable();
        } finally {
            Settings.resetForTests();
            Log.configure(LogLevel.INFO, Map.of(), null);
        }
        System.out.println("TUTTI I TEST RISERULES PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    private static CharacterSheet sheet(RiseChoice r) {
        return new CharacterSheet("t", "Test", "", "", "", 0, 0, 1, 3, 3, 3, 3, 3, 3, r);
    }

    private static CharacterComponent lying(CharacterSheet s, HitKind k) {
        CharacterComponent c = new CharacterComponent(s, 0);
        c.bTouched = true;
        c.hitKind = k;
        return c;
    }

    private static String choice(RiseRules r, RiseChoice p, HitKind k) {
        return r.choose(lying(sheet(p), k)).id();
    }

    private static void testPrecedence() {
        RiseRules r = new RiseRules(Settings.animations());
        Map<HitKind, String> mRule = Map.of(HitKind.MISCHIA, "rialzo_scattante", HitKind.DIRETTO, "rialzo_fatica", HitKind.ESPLOSIONE, "rialzo_comico");
        for (HitKind k : HitKind.values()) {
            LogTest.assertEquals(mRule.get(k), choice(r, RiseChoice.NONE, k), "regola per " + k);
            LogTest.assertEquals("raddrizzarsi", choice(r, new RiseChoice("raddrizzarsi", Map.of()), k), "scheda per tutto, " + k);
            for (HitKind o : HitKind.values()) {
                String mExpected = o == k ? "rialzo_fatica" : "rialzo_scattante";
                LogTest.assertEquals(mExpected, choice(r, new RiseChoice("rialzo_scattante", Map.of(k, "rialzo_fatica")), o), "scheda per " + k + ", colpo " + o);
            }
        }
    }

    private static void testNotLying() {
        CharacterComponent c = lying(sheet(new RiseChoice("rialzo_comico", Map.of())), HitKind.DIRETTO);
        c.bTouched = false;
        LogTest.assertEquals("raddrizzarsi", new RiseRules(Settings.animations()).choose(c).id(), "chi non si e' disteso");
    }

    /** Nome inesistente, o di un'animazione che non serve a rialzarsi: vale la scelta successiva. */
    private static void testUnknownIsSkipped() {
        RiseRules r = new RiseRules(Settings.animations());
        for (String mBad : List.of("non_esiste", "cammino")) {
            LogTest.assertEquals("rialzo_scattante", choice(r, new RiseChoice("rialzo_scattante", Map.of(HitKind.DIRETTO, mBad)), HitKind.DIRETTO), "poi la scheda per tutto");
            LogTest.assertEquals("rialzo_fatica", choice(r, new RiseChoice(mBad, Map.of()), HitKind.DIRETTO), "poi la regola");
        }
    }

    private static void testCheck() throws Exception {
        TeamSettings t = Settings.teams().get(0);
        TeamSettings mBad = new TeamSettings(t.name(), t.color(), List.of(sheet(new RiseChoice("rialzo_fatica", Map.of(HitKind.DIRETTO, "non_esiste")))));
        List<String> l = AnimationLibraryTest.problems(() -> RiseRules.check(List.of(mBad), Settings.animations()));
        LogTest.assertTrue(l.size() == 1 && l.get(0).contains("[ERROR]") && l.get(0).contains("non_esiste"), "un ERROR: " + l);
        LogTest.assertEquals(List.of(), AnimationLibraryTest.problems(() -> RiseRules.check(Settings.teams(), Settings.animations())), "schede del gioco valide");
    }

    private static void testForce() {
        RiseRules r = new RiseRules(Settings.animations());
        r.force("rialzo_fatica");
        LogTest.assertEquals("rialzo_fatica", choice(r, new RiseChoice("rialzo_scattante", Map.of()), HitKind.ESPLOSIONE), "imposta");
        r.force(null);
        LogTest.assertEquals("rialzo_comico", choice(r, RiseChoice.NONE, HitKind.ESPLOSIONE), "di nuovo la regola");
    }

    private static CharacterSheet shipped(String mId, String mName) {
        CharacterSheet s = CharacterSheet.from(mId, ConfigLoader.load(Settings.DEFAULT_CONFIG_DIR.resolve("characters").resolve(mId + ".properties")));
        LogTest.assertEquals(mName, s.name(), "scheda " + mId);
        return s;
    }

    private static void testShippedSheets() {
        RiseRules r = new RiseRules(Settings.animations());
        for (HitKind k : HitKind.values()) {
            LogTest.assertEquals("rialzo_fatica", r.choose(lying(shipped("mainframe_2", "Marax"), k)).id(), "Marax, " + k);
            LogTest.assertEquals("rialzo_scattante", r.choose(lying(shipped("consulente_2", "Sinergia"), k)).id(), "Sinergia, " + k);
            LogTest.assertEquals("rialzo_scattante", r.choose(lying(shipped("mainframe_1", "Luigy"), k)).id(), "Luigy, " + k);
        }
        LogTest.assertEquals("rialzo_comico", r.choose(lying(shipped("consulente_1", "Fabry"), HitKind.ESPLOSIONE)).id(), "Fabry segue il colpo");
    }

    /** Senza nemmeno un file si gioca lo stesso. */
    private static void testNothingUsable() throws Exception {
        Log.configure(LogLevel.OFF, Map.of(), null);
        RiseRules r = new RiseRules(AnimationLibrary.load(Files.createTempDirectory("animazioni")));
        LogTest.assertTrue(r.choose(lying(sheet(RiseChoice.NONE), HitKind.DIRETTO)).duration() > 0, "riserva nel codice");
        AnimationLibrary a = AnimationLibrary.load(Path.of("non", "esiste"));
        LogTest.assertTrue(new RiseRules(a).choose(lying(sheet(RiseChoice.NONE), HitKind.DIRETTO)).duration() > 0, "riserva senza cartella");
    }
}
