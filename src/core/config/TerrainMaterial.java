package core.config;

/**********************************************************************************************
 * Tema del terreno: cella dell'atlas 3x3 (textures/terrains/terrain_atlas.png) e
 * immagine di sfondo. PLAIN non usa l'atlas ma i colori colorDirt/colorDirtDeep.
 */
public enum TerrainMaterial {
    PLAIN(-1, -1, ""),
    DIRT(0, 0, "01_earth.png"),
    SAND(1, 0, "02_sand.png"),
    ROCK(2, 0, "03_rock.png"),
    MOSS(0, 1, "04_moss.png"),
    ICE(1, 1, "05_ice.png"),
    LAVA(2, 1, "06_volcanic.png"),
    SANDSTONE(0, 2, "07_sandstone.png"),
    CRYSTAL(1, 2, "08_alien.png"),
    CLAY(2, 2, "09_red_clay.png");

    /** Celle per lato dell'atlas. */
    public static final int ATLAS_GRID = 3;

    private final int nColumn;
    private final int nRow;
    private final String mBackground;


    TerrainMaterial(int nColumn, int nRow, String mBackground) {
        this.nColumn = nColumn;
        this.nRow = nRow;
        this.mBackground = mBackground;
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
}
