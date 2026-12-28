package core.config;

/**********************************************************************************************
 * Tema del terreno: cella dell'atlas 3x3 (textures/terrains/terrain_atlas.png),
 * immagine di sfondo e clima. PLAIN non usa l'atlas ma i colori colorDirt/colorDirtDeep.
 */
public enum TerrainMaterial {
    PLAIN(-1, -1, "", ""),
    DIRT(0, 0, "01_earth.png", "foglie"),
    SAND(1, 0, "02_sand.png", "sabbia"),
    ROCK(2, 0, "03_rock.png", "polvere"),
    MOSS(0, 1, "04_moss.png", "foglie"),
    ICE(1, 1, "05_ice.png", "neve"),
    LAVA(2, 1, "06_volcanic.png", "cenere"),
    SANDSTONE(0, 2, "07_sandstone.png", "sabbia"),
    CRYSTAL(1, 2, "08_alien.png", "cristalli"),
    CLAY(2, 2, "09_red_clay.png", "sabbia");

    /** Celle per lato dell'atlas. */
    public static final int ATLAS_GRID = 3;

    private final int nColumn;
    private final int nRow;
    private final String mBackground;
    private final String mClimate;


    TerrainMaterial(int nColumn, int nRow, String mBackground, String mClimate) {
        this.nColumn = nColumn;
        this.nRow = nRow;
        this.mBackground = mBackground;
        this.mClimate = mClimate;
    }

    public boolean hasTile() {
        return this.nColumn >= 0;
    }

    public int column() {
        return this.nColumn;
    }

    public int row() {
        return this.nRow;
    }

    /** File in resources/backgrounds/ associato al tema; vuoto = nessuno. */
    public String background() {
        return this.mBackground;
    }

    /** Cartella in resources/climates/ associata al tema; vuoto = nessuna. */
    public String climate() {
        return this.mClimate;
    }
}
