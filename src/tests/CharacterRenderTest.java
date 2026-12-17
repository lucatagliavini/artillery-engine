package tests;

import core.Settings;
import core.config.CharacterSettings;
import core.config.CharacterSheet;
import core.config.TeamSettings;
import core.log.Log;
import core.log.LogLevel;
import ecs.Entity;
import ecs.World;
import ecs.components.CharacterComponent;
import ecs.components.CharacterComponent.State;
import ecs.components.ShapeRenderComponent;
import game.Bodies;
import graphics.Texture;
import graphics.puppet.CharacterRenderSystem;
import graphics.puppet.PuppetCast;
import graphics.puppet.PuppetParts;
import graphics.puppet.PuppetParts.Part;
import graphics.renderer2d.Camera2D;
import graphics.renderer2d.Renderer2D;
import graphics.renderer2d.Viewport;
import javafx.scene.canvas.Canvas;
import resources.TextureLoader;
import terrain.TerrainMask;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Test headless del disegno dei personaggi: pezzi delle squadre, ordine, stato del renderer. */
public class CharacterRenderTest {

    public static void runAllTests() throws Exception {
        Log.configure(LogLevel.OFF, Map.of(), null);
        try {
            Settings.load(Settings.DEFAULT_CONFIG_DIR, null);
            Log.configure(LogLevel.OFF, Map.of(), null);
            testDrawPriority();
            testCharacterHasNoShape();
            testCast();
            testRender();
        } finally {
            TextureLoader.clearCache();
            Settings.resetForTests();
            Log.configure(LogLevel.INFO, Map.of(), null);
        }
        System.out.println("TUTTI I TEST CHARACTER RENDER PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    private static CharacterComponent character(State mState, boolean bWalking) {
        CharacterComponent c = new CharacterComponent(Settings.teams().get(0).members().get(0), 0);
        c.enter(mState);
        c.bWalking = bWalking;
        return c;
    }

    /** Fermi dietro, poi chi si muove, davanti chi e' di turno. */
    private static void testDrawPriority() {
        int nStill = CharacterRenderSystem.priority(character(State.GROUNDED, false), false);
        int nWalking = CharacterRenderSystem.priority(character(State.GROUNDED, true), false);
        int nBlown = CharacterRenderSystem.priority(character(State.BLOWN, false), false);
        int nActive = CharacterRenderSystem.priority(character(State.GROUNDED, false), true);
        LogTest.assertTrue(nStill < nWalking, "chi cammina davanti ai fermi");
        LogTest.assertEquals(nWalking, nBlown, "chi vola conta come in movimento");
        LogTest.assertTrue(nWalking < nActive, "chi e' di turno davanti a tutti");
    }

    private static void testCharacterHasNoShape() {
        World w = new World();
        Entity e = Bodies.character(w, 0, 0, Settings.teams().get(0).members().get(0), 0, CharacterSettings.defaults());
        LogTest.assertTrue(w.getComponent(e, ShapeRenderComponent.class) == null, "niente cerchio per i personaggi");
    }

    /** Stessa scheda in due squadre = colori diversi; pezzi uguali a quelli costruiti uno alla volta; fogli rilasciati. */
    private static void testCast() {
        CharacterSheet mSheet = Settings.teams().get(1).members().get(0);
        TextureLoader.clearCache();
        PuppetCast mCast = PuppetCast.load(List.of(
                new TeamSettings("A", 0xFF3F73C4, List.of(mSheet)), new TeamSettings("B", 0xFFE8701A, List.of(mSheet))));
        LogTest.assertEquals(0, TextureLoader.getCacheSize(), "fogli tolti dalla memoria");
        int[] iBlue = torso(mCast.get(0, mSheet)), iOrange = torso(mCast.get(1, mSheet));
        LogTest.assertTrue(!Arrays.equals(iBlue, iOrange), "colore della squadra");
        LogTest.assertTrue(Arrays.equals(iOrange, torso(PuppetParts.build(mSheet, 0xFFE8701A))), "uguale alla costruzione singola");
        TextureLoader.clearCache();
    }

    private static int[] torso(PuppetParts p) {
        Texture t = p.get(Part.TORSO, false, 0).texture();
        return t.getPixels();
    }

    private static void testRender() {
        List<TeamSettings> mTeams = Settings.teams();
        World w = new World();
        Entity mFirst = null;
        for (State s : State.values()) {
            Entity e = Bodies.character(w, 100 + 50 * s.ordinal(), 100, mTeams.get(1).members().get(0), 1, CharacterSettings.defaults());
            w.getComponent(e, CharacterComponent.class).enter(s);
            if (mFirst == null) mFirst = e;
        }
        Entity mActive = mFirst;
        Renderer2D r = new Renderer2D(new Canvas(320, 200).getGraphicsContext2D(), new Viewport(320, 200));
        w.registerSystem(new CharacterRenderSystem(r, new Camera2D(0, 0, 1.0), () -> mActive, CharacterSettings.defaults(),
                PuppetCast.load(mTeams), new TerrainMask(320, 200), () -> 1.0));
        r.begin(0xFF000000);
        w.render(0);
        r.pushTransform();
        r.popTransform();
        r.end();
        LogTest.assertTrue(r.isClean(), "push e pop bilanciati");
    }
}
