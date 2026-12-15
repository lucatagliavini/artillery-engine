package tests;

import core.config.ConfigLoader;
import core.config.MapSettings;
import core.config.TerrainMaterial;
import core.log.Log;
import core.log.LogLevel;
import graphics.Texture;
import terrain.TerrainMask;
import terrain.TerrainRenderer;
import terrain.TerrainTile;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Test headless delle tile dell'atlas del terreno: ritaglio, ripetibilita' e uso nel renderer. */
public class TerrainTileTest {

    private static final int CELL = 200;

    public static void runAllTests() {
        Log.configure(LogLevel.OFF, Map.of(), null);
        MapSettings s = MapSettings.from(ConfigLoader.load(Path.of("non-esiste", "map.properties")));
        testCropsRightCell();
        testSeamless();
        testBadAtlas();
        testMaterialCells();
        testToneColor();
        testRendererUsesTile(s);
        Log.configure(LogLevel.INFO, Map.of(), null);
        System.out.println("TUTTI I TEST TERRAINTILE PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    /** Ogni cella ha un colore uniforme diverso: la tile non deve contenere pixel delle vicine. */
    private static void testCropsRightCell() {
        Texture mAtlas = new Texture(CELL * 3, CELL * 3);
        for (int y = 0; y < CELL * 3; y++) {
            for (int x = 0; x < CELL * 3; x++) mAtlas.setPixel(x, y, cellColor(x / CELL, y / CELL));
        }
        for (TerrainMaterial mMaterial : TerrainMaterial.values()) {
            if (!mMaterial.hasTile()) continue;
            Texture mTile = TerrainTile.fromAtlas(mAtlas, mMaterial);
            int iExpected = cellColor(mMaterial.column(), mMaterial.row());
            for (int iPixel : mTile.getPixels()) {
                LogTest.assertEquals(iExpected, iPixel, "pixel della cella " + mMaterial);
            }
        }
    }

    /** Con una sfumatura 0->200 su tutta la cella il salto al bordo deve sparire. */
    private static void testSeamless() {
        Texture mAtlas = new Texture(CELL * 3, CELL * 3);
        for (int y = 0; y < CELL * 3; y++) {
            for (int x = 0; x < CELL * 3; x++) {
                mAtlas.setPixel(x, y, 0xFF000000 | ((x % CELL) << 16) | ((y % CELL) << 8));
            }
        }
        Texture mTile = TerrainTile.fromAtlas(mAtlas, TerrainMaterial.DIRT);
        int w = mTile.getWidth();
        int h = mTile.getHeight();
        for (int i = 0; i < h; i++) {
            int nJump = Math.abs(red(mTile.getPixel(w - 1, i)) - red(mTile.getPixel(0, i)));
            LogTest.assertTrue(nJump <= 8, "giunta orizzontale: salto " + nJump);
        }
        for (int i = 0; i < w; i++) {
            int nJump = Math.abs(green(mTile.getPixel(i, h - 1)) - green(mTile.getPixel(i, 0)));
            LogTest.assertTrue(nJump <= 8, "giunta verticale: salto " + nJump);
        }
    }

    private static void testBadAtlas() {
        LogTest.assertTrue(TerrainTile.fromAtlas(null, TerrainMaterial.DIRT) == null, "atlas assente -> null");
        LogTest.assertTrue(TerrainTile.fromAtlas(new Texture(9, 9), TerrainMaterial.DIRT) == null, "atlas troppo piccolo -> null");
        LogTest.assertTrue(TerrainTile.fromAtlas(new Texture(600, 600), TerrainMaterial.PLAIN) == null, "PLAIN -> null");
    }

    private static void testMaterialCells() {
        Set<Integer> mCells = new HashSet<>();
        for (TerrainMaterial mMaterial : TerrainMaterial.values()) {
            if (mMaterial.hasTile()) mCells.add(mMaterial.row() * 3 + mMaterial.column());
        }
        LogTest.assertEquals(9, mCells.size(), "nove celle distinte");
    }

    /** 30% scuro, 40% medio, 30% chiaro: il tono sceglie la fascia. */
    private static void testToneColor() {
        Texture t = new Texture(10, 10);
        for (int i = 0; i < 100; i++) t.setPixel(i, i % 10 < 3 ? 0xFF101010 : i % 10 < 7 ? 0xFF806040 : 0xFFF0F0F0);
        LogTest.assertEquals(0xFF101010, TerrainTile.toneColor(t, 0.0), "tono scuro");
        LogTest.assertEquals(0xFF806040, TerrainTile.toneColor(t, 0.5), "tono mediano");
        LogTest.assertEquals(0xFFF0F0F0, TerrainTile.toneColor(t, 1.0), "tono chiaro");
        Texture mSingle = new Texture(1, 1);
        mSingle.clear(0xFF123456);
        LogTest.assertEquals(0xFF123456, TerrainTile.toneColor(mSingle, 1.0), "un solo pixel");
    }

    private static void testRendererUsesTile(MapSettings s) {
        TerrainMask mMask = new TerrainMask(40, 40);
        for (int y = 10; y < 40; y++) for (int x = 0; x < 40; x++) mMask.set(x, y, TerrainMask.DIRT);
        Texture mTile = new Texture(7, 7);
        mTile.clear(0xFF640000);
        mTile.setPixel(3, 2, 0xFF006400);
        TerrainRenderer mTerrain = new TerrainRenderer(mMask, s, mTile);

        LogTest.assertEquals(mTerrain.edgeColorAt(10), mTerrain.colorAt(20, 10), "bordo sopra la tile");
        // (24, 30) -> cella (3, 2) della tile 7x7.
        int iMarked = mTerrain.colorAt(24, 30);
        LogTest.assertTrue(green(iMarked) > 0 && red(iMarked) == 0, "pixel della tile ripetuto");
        LogTest.assertTrue(red(mTerrain.colorAt(25, 39)) < red(mTerrain.colorAt(25, 16)), "piu' scuro in profondita'");
        LogTest.assertEquals(0xFF, mTerrain.colorAt(25, 39) >>> 24, "terreno opaco");
    }

    private static int cellColor(int nColumn, int nRow) {
        return 0xFF000000 | ((nColumn * 80 + 20) << 16) | ((nRow * 80 + 20) << 8);
    }

    private static int red(int c) {
        return (c >> 16) & 0xFF;
    }

    private static int green(int c) {
        return (c >> 8) & 0xFF;
    }
}
