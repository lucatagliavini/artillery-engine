package core.config;

/**********************************************************************************************
 * Impostazioni della camera (game.properties).
 * @param smoothing velocita' di avvicinamento all'obiettivo (1/s)
 * @param zoomMax zoom massimo
 * @param zoomStep fattore di zoom per scatto di rotella
 * @param keyPanSpeed velocita' di pan da tastiera (px schermo/s)
 * @param lookAhead col tasto destro, px di vista per ogni px del mouse dal centro dello schermo
 * @param debugCarveRadius raggio del cratere di debug (Maiusc + click destro)
 */
public record CameraSettings(double smoothing, double zoomMax, double zoomStep, double keyPanSpeed, double lookAhead,
                             int debugCarveRadius) {

    public static CameraSettings from(ConfigLoader c) {
        return new CameraSettings(
                c.getDouble("camera.smoothing", 10.0, 0.1, 100.0),
                c.getDouble("camera.zoomMax", 2.0, 0.5, 8.0),
                c.getDouble("camera.zoomStep", 1.15, 1.01, 2.0),
                c.getDouble("camera.keyPanSpeed", 900.0, 0.0, 5000.0),
                c.getDouble("camera.lookAhead", 2.5, 0.0, 6.0),
                c.getInt("debug.carveRadius", 40, 1, 500));
    }
}
