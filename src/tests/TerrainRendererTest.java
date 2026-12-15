package tests;

import core.config.ConfigLoader;
import core.config.MapSettings;
import core.log.Log;
import core.log.LogLevel;
import graphics.renderer2d.Renderer2D;
import graphics.renderer2d.Viewport;
import javafx.scene.canvas.Canvas;
import terrain.TerrainMask;
import terrain.TerrainRenderer;

import java.nio.file.Path;
import java.util.Map;

/** Test headless dei colori del terreno e dell'aggiornamento dopo un cratere. */
public class TerrainRendererTest {

    public static void runAllTests() {
        Log.configure(LogLevel.ERROR, Map.of(), null);
        MapSettings s = MapSettings.from(ConfigLoader.load(Path.of("non-esiste", "map.properties")));
        Log.configure(LogLevel.INFO, Map.of(), null);
        testColorsAndCarve(s);
        testGrassOnSteepSides(s);
        testScorch(s);
        testScorchOutOfMap(s);
        System.out.println("TUTTI I TEST TERRAINRENDERER PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static void testColorsAndCarve(MapSettings s) {
        TerrainMask mMask = new TerrainMask(40, 40);
        for (int y = 20; y < 40; y++) for (int x = 0; x < 40; x++) mMask.set(x, y, TerrainMask.DIRT);
        for (int y = 0; y < 40; y++) mMask.set(0, y, TerrainMask.BEDROCK);
        mMask.consumeDirtyRect();
        TerrainRenderer mTerrain = new TerrainRenderer(mMask, s);

        LogTest.assertEquals(0, mTerrain.colorAt(10, 10), "cielo trasparente");
        LogTest.assertEquals(mTerrain.edgeColorAt(20), mTerrain.colorAt(10, 20), "erba sul bordo superiore");
        int iDeep = mTerrain.colorAt(10, 39);
        LogTest.assertTrue(iDeep != mTerrain.edgeColorAt(39) && (iDeep >>> 24) == 0xFF, "terra profonda opaca");
        LogTest.assertEquals(s.colorBedrock(), mTerrain.colorAt(0, 30), "bedrock");
        LogTest.assertEquals(s.colorDirt(), mTerrain.dustColor(), "polvere senza tile");
        LogTest.assertEquals(mTerrain.colorAt(10, 39), mTerrain.texture().getPixel(10, 39), "texture riempita");

        mMask.carveCircle(20, 30, 4);
        Renderer2D mRenderer = new Renderer2D(new Canvas(40, 40).getGraphicsContext2D(), new Viewport(40, 40));
        mTerrain.sync(mRenderer);
        LogTest.assertEquals(0, mTerrain.texture().getPixel(20, 30), "cratere trasparente");
        LogTest.assertEquals(mTerrain.edgeColorAt(35), mTerrain.texture().getPixel(20, 35), "erba sul nuovo bordo");
    }

    private static int sum(int c) {
        return ((c >> 16) & 0xFF) + ((c >> 8) & 0xFF) + (c & 0xFF);
    }

    private static void testScorch(MapSettings s) {
        LogTest.assertEquals(12, s.scorchWidth(), "larghezza predefinita");
        TerrainMask mMask = new TerrainMask(100, 100);
        TerrainCollisionTest.fill(mMask, 0, 0, 100, 100, TerrainMask.DIRT);
        TerrainCollisionTest.fill(mMask, 64, 50, 66, 51, TerrainMask.BEDROCK);
        mMask.consumeDirtyRect();
        TerrainRenderer mTerrain = new TerrainRenderer(mMask, s);
        Renderer2D mRenderer = new Renderer2D(new Canvas(100, 100).getGraphicsContext2D(), new Viewport(100, 100));
        int iNear = mTerrain.colorAt(50, 64), iFar = mTerrain.colorAt(50, 80);
        mMask.carveCircle(50, 50, 10);
        mTerrain.scorch(50, 50, 10);
        mTerrain.sync(mRenderer);
        int iBurnt = mTerrain.texture().getPixel(50, 64);
        LogTest.assertTrue(sum(iBurnt) < sum(iNear) && (iBurnt >>> 24) == 0xFF, "annerito vicino al cratere");
        LogTest.assertEquals(iFar, mTerrain.texture().getPixel(50, 80), "lontano invariato");
        LogTest.assertEquals(0, mTerrain.texture().getPixel(50, 50), "cratere trasparente");
        LogTest.assertEquals(s.colorBedrock(), mTerrain.texture().getPixel(64, 50), "bedrock non si brucia");
        mTerrain.scorch(50, 50, 10);
        mTerrain.sync(mRenderer);
        LogTest.assertEquals(iBurnt, mTerrain.texture().getPixel(50, 64), "bruciare due volte non cambia");
    }

    private static void testScorchOutOfMap(MapSettings s) {
        TerrainMask mMask = new TerrainMask(40, 40);
        TerrainCollisionTest.fill(mMask, 0, 0, 40, 40, TerrainMask.DIRT);
        mMask.consumeDirtyRect();
        TerrainRenderer mTerrain = new TerrainRenderer(mMask, s);
        int iCorner = mTerrain.colorAt(0, 0);
        mTerrain.scorch(-5, -5, 4);
        LogTest.assertTrue(sum(mTerrain.colorAt(0, 0)) < sum(iCorner), "centro fuori mappa: angolo annerito");
        mTerrain.scorch(-500, -500, 10);
        mTerrain.scorch(Double.NaN, 5, 10);
        mTerrain.scorch(5, 5, Double.POSITIVE_INFINITY);
    }

    /** Su una parete verticale l'erba copre il fianco (2 px), non solo la cima. */
    private static void testGrassOnSteepSides(MapSettings s) {
        TerrainMask mMask = new TerrainMask(40, 40);
        for (int y = 5; y < 40; y++) for (int x = 20; x < 40; x++) mMask.set(x, y, TerrainMask.DIRT);
        mMask.consumeDirtyRect();
        TerrainRenderer mTerrain = new TerrainRenderer(mMask, s);
        LogTest.assertEquals(mTerrain.edgeColorAt(30), mTerrain.colorAt(20, 30), "fianco: colonna esterna");
        LogTest.assertEquals(mTerrain.edgeColorAt(30), mTerrain.colorAt(21, 30), "fianco: seconda colonna");
        LogTest.assertTrue(mTerrain.colorAt(22, 30) != mTerrain.edgeColorAt(30), "fianco: interno senza erba");
    }
}
