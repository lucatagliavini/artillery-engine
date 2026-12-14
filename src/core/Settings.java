package core;

/**********************************************************************************************
 * Classe statica che raccoglie tutte le impostazioni importanti e modificabili, in futuro
 * potrebbe caricarle da un file di config, che se non esiste, creerebbe coi suoi default.
 *
 */
public class Settings {

    // WINDOW GRAPHICS:
    public static final String WINDOW_TITLE = "DukeEngine - [v0.1]";
    public static final int WINDOW_WIDTH    = 1280;
    public static final int WINDOW_HEIGHT   = 720;
    public static final double WINDOW_ASPECT_RATIO = ((double)WINDOW_WIDTH / (double)WINDOW_HEIGHT);

    // CANVAS SIZE (Buffer to DRAW):
    public static final int CANVAS_WIDTH    = 800;
    public static final int CANVAS_HEIGHT   = 600;

    // PHYSICS FRAMES (UPDATE)
    public static final double UPS           = 120.0;
}
