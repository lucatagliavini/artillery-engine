package core.config;

/**********************************************************************************************
 * Impostazioni dell'acqua e delle particelle (map.properties), vedi design sez. 5.11/5.12.
 * @param level altezza della superficie a riposo, misurata dal fondo della mappa (px)
 * @param columnSpacing distanza tra le colonne-molla (px)
 * @param stiffness rigidita' k delle molle
 * @param damping smorzamento d
 * @param waveSpeed velocita' di propagazione c (px/s)
 * @param ambientAmplitude ampiezza delle onde di sottofondo (px)
 * @param windAmplitudeFactor aumento relativo dell'ampiezza con vento pieno
 * @param maxDisplacement spostamento massimo di una colonna (px)
 * @param splashImpulse fattore dell'impulso di uno splash
 * @param ambientBubblesPerSecond bolle che salgono spontanee dal fondale
 * @param dropGravity gravita' delle gocce (px/s^2)
 * @param particlesMax capacita' del sistema di particelle
 * @param colorTop colore dell'acqua in superficie (strato anteriore)
 * @param colorBottom colore dell'acqua sul fondo (strato anteriore)
 * @param colorBack colore dello strato posteriore
 */
public record WaterSettings(
        double level,
        double columnSpacing,
        double stiffness,
        double damping,
        double waveSpeed,
        double ambientAmplitude,
        double windAmplitudeFactor,
        double maxDisplacement,
        double splashImpulse,
        double ambientBubblesPerSecond,
        double dropGravity,
        int particlesMax,
        int colorTop,
        int colorBottom,
        int colorBack) {

    public static WaterSettings from(ConfigLoader c) {
        return new WaterSettings(
                c.getDouble("water.level", 140.0, 0.0, 10000.0),
                c.getDouble("water.columnSpacing", 4.0, 1.0, 64.0),
                c.getDouble("water.stiffness", 14.0, 0.0, 500.0),
                c.getDouble("water.damping", 1.6, 0.0, 50.0),
                c.getDouble("water.waveSpeed", 220.0, 0.0, 5000.0),
                c.getDouble("water.ambientAmplitude", 4.0, 0.0, 100.0),
                c.getDouble("water.windAmplitudeFactor", 1.5, 0.0, 10.0),
                c.getDouble("water.maxDisplacement", 90.0, 1.0, 1000.0),
                c.getDouble("water.splashImpulse", 0.35, 0.0, 10.0),
                c.getDouble("water.ambientBubblesPerSecond", 1.5, 0.0, 100.0),
                c.getDouble("particles.gravity", 900.0, 0.0, 10000.0),
                c.getInt("particles.max", 2000, 0, 100000),
                c.getColor("water.colorTop", 0xB846AADC),
                c.getColor("water.colorBottom", 0xEB081E46),
                c.getColor("water.colorBack", 0xE61E4678));
    }
}
