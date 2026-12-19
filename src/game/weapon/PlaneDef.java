package game.weapon;

import core.config.ConfigLoader;
import core.log.Log;
import core.log.LogCategory;

import java.nio.file.Path;

/**
 * Velivolo delle incursioni, da resources/weapons/velivoli/&lt;id&gt;/velivolo.properties.
 * @param speed velocita' (px/s)
 * @param altitude quota nel mondo (px, negativa = sopra il bordo alto della mappa)
 * @param size lunghezza disegnata (px nel mondo)
 */
public record PlaneDef(String id, double speed, double altitude, double size) {

    public static final String PROPERTIES = "velivolo.properties";

    /** @param mRoot cartella delle armi */
    public static PlaneDef load(Path mRoot, String mId) {
        ConfigLoader c = ConfigLoader.load(mRoot.resolve("velivoli").resolve(mId).resolve(PROPERTIES));
        PlaneDef p = new PlaneDef(mId, c.getDouble("speed", 600.0, 50.0, 5000.0), c.getDouble("altitude", -40.0, -1000.0, 1000.0),
                c.getDouble("size", 120.0, 10.0, 1000.0));
        c.effectiveValues().forEach((mKey, mValue) -> Log.info(LogCategory.CONFIG, "plane " + mId + " " + mKey + " = " + mValue));
        return p;
    }
}
