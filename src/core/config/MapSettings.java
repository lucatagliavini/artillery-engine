package core.config;

import java.util.OptionalInt;
import java.util.OptionalLong;

/**********************************************************************************************
 * Impostazioni della mappa e del terreno, lette da map.properties.
 * Colori in ARGB (opachi o con alpha). ambientLight: 1 = giorno pieno, 0 = buio totale.
 * climate: cartella in resources/climates/, vuoto = nessuno; climateIntensity moltiplica il numero di elementi.
 */
public record MapSettings(
        double widthScreens,
        double heightScreens,
        OptionalLong seed,
        int borderThickness,
        double groundBase,
        double groundAmplitude,
        double surfaceScale,
        int octaves,
        double persistence,
        double edgeFalloff,
        double caveScale,
        double caveThreshold,
        int caveMinDepth,
        int minChunkPixels,
        TerrainMaterial material,
        double depthShade,
        int grassThickness,
        int colorDirt,
        int colorDirtDeep,
        double edgeTone,
        OptionalInt colorGrass,
        int colorBedrock,
        int scorchWidth,
        String background,
        int colorSky,
        double ambientLight,
        String climate,
        double climateIntensity) {

    /** Larghezza della mappa in pixel di mondo, dato la larghezza virtuale. */
    public int mapWidth(int nVirtualWidth) {
        return (int) Math.round(nVirtualWidth * this.widthScreens);
    }

    /** Altezza della mappa in pixel di mondo, dato l'altezza virtuale. */
    public int mapHeight(int nVirtualHeight) {
        return (int) Math.round(nVirtualHeight * this.heightScreens);
    }

    /** Vuoto = sfondo del tema; "none" = nessuno (solo colorSky); altrimenti il file indicato. */
    private static String backgroundFor(String mValue, TerrainMaterial mMaterial) {
        if (mValue.isBlank()) return mMaterial.background();
        return mValue.equalsIgnoreCase("none") ? "" : mValue;
    }

    /** Vuoto = clima del tema; "none" = nessuno; altrimenti la cartella indicata. */
    private static String climateFor(String mValue, TerrainMaterial mMaterial) {
        if (mValue.isBlank()) return mMaterial.climate();
        return mValue.equalsIgnoreCase("none") ? "" : mValue;
    }

    /** Legge tutte le chiavi con i default e i range della configurazione. */
    public static MapSettings from(ConfigLoader c) {
        TerrainMaterial mMaterial = c.getEnum("terrain.material", TerrainMaterial.class, TerrainMaterial.DIRT);
        return new MapSettings(
                c.getDouble("map.widthScreens", 3.0, 1.0, 10.0),
                c.getDouble("map.heightScreens", 1.5, 1.0, 5.0),
                c.getOptionalLong("map.seed"),
                c.getInt("map.borderThickness", 8, 2, 64),
                c.getDouble("terrain.groundBase", 0.60, 0.1, 0.9),
                c.getDouble("terrain.groundAmplitude", 0.25, 0.0, 0.8),
                c.getDouble("terrain.surfaceScale", 0.0025, 0.0001, 0.05),
                c.getInt("terrain.octaves", 5, 1, 8),
                c.getDouble("terrain.persistence", 0.5, 0.1, 0.9),
                c.getDouble("terrain.edgeFalloff", 0.08, 0.0, 0.4),
                c.getDouble("terrain.caveScale", 0.006, 0.0005, 0.1),
                c.getDouble("terrain.caveThreshold", 0.30, -1.0, 1.0),
                c.getInt("terrain.caveMinDepth", 40, 0, 1000),
                c.getInt("terrain.minChunkPixels", 150, 0, 100000),
                mMaterial,
                c.getDouble("terrain.depthShade", 0.45, 0.0, 1.0),
                c.getInt("terrain.grassThickness", 4, 0, 32),
                c.getColor("terrain.colorDirt", 0xFF8A6440),
                c.getColor("terrain.colorDirtDeep", 0xFF3E2A1A),
                c.getDouble("terrain.edgeTone", 0.1, 0.0, 1.0),
                c.getOptionalColor("terrain.colorGrass"),
                c.getColor("terrain.colorBedrock", 0xFF6B6B75),
                c.getInt("terrain.scorchWidth", 12, 0, 100),
                backgroundFor(c.getString("map.background", ""), mMaterial),
                c.getColor("map.colorSky", 0xFF1B2440),
                c.getDouble("light.ambient", 1.0, 0.0, 1.0),
                climateFor(c.getId("climate", "", true), mMaterial),
                c.getDouble("climate.intensity", 1.0, 0.0, 2.0));
    }
}
