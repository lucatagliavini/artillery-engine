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
 * @param colorCrest linea della cresta e anelli delle bolle scoppiate
 * @param colorHighlight riflesso sotto la cresta e cresta dello strato posteriore
 * @param colorDrop gocce degli splash
 * @param colorBubble contorno delle bolle
 * @param colorBubbleFill interno delle bolle (alpha 0 = solo contorno)
 * @param bubbleMinRadius raggio minimo delle bolle spontanee (px)
 * @param bubbleMaxRadius raggio massimo delle bolle spontanee (px)
 * @param bubbleSpeed moltiplicatore della velocita' di salita delle bolle
 * @param bubblesOnTop bolle nello strato anteriore, davanti al terreno (liquidi opachi)
 * @param sinkTime secondi sott'acqua prima che un corpo venga rimosso
 * @param drag attrito dell'acqua sui corpi (1/s)
 * @param buoyancy galleggiamento come frazione della gravita' (1 = sospeso)
 * @param sinkBubblesPerSecond bolle emesse da un corpo che affonda
 * @param lightReach portata della luce del liquido sopra la superficie (px, 0 = non fa luce)
 * @param bubbleFlames le bolle che scoppiano in superficie lasciano una fiammella
 * @param ambientSpeed moltiplicatore della velocita' delle onde di sottofondo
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
        int colorBack,
        int colorCrest,
        int colorHighlight,
        int colorDrop,
        int colorBubble,
        int colorBubbleFill,
        double bubbleMinRadius,
        double bubbleMaxRadius,
        double bubbleSpeed,
        boolean bubblesOnTop,
        double sinkTime,
        double drag,
        double buoyancy,
        double sinkBubblesPerSecond,
        double lightReach,
        boolean bubbleFlames,
        double ambientSpeed) {

    public static WaterSettings from(ConfigLoader c) {
        LiquidType t = c.getEnum("water.type", LiquidType.class, LiquidType.WATER);
        double fMinRadius = c.getDoubleOrAuto("water.bubbleMinRadius", t.fBubbleMinRadius, 0.5, 30.0);
        double fMaxRadius = c.getDoubleOrAuto("water.bubbleMaxRadius", t.fBubbleMaxRadius, 0.5, 30.0);
        return new WaterSettings(
                c.getDouble("water.level", 140.0, 0.0, 10000.0),
                c.getDouble("water.columnSpacing", 4.0, 1.0, 64.0),
                c.getDouble("water.stiffness", 14.0, 0.0, 500.0),
                c.getDoubleOrAuto("water.damping", t.fDamping, 0.0, 50.0),
                c.getDoubleOrAuto("water.waveSpeed", t.fWaveSpeed, 0.0, 5000.0),
                c.getDouble("water.ambientAmplitude", 4.0, 0.0, 100.0),
                c.getDouble("water.windAmplitudeFactor", 1.5, 0.0, 10.0),
                c.getDouble("water.maxDisplacement", 90.0, 1.0, 1000.0),
                c.getDouble("water.splashImpulse", 0.35, 0.0, 10.0),
                c.getDoubleOrAuto("water.ambientBubblesPerSecond", t.fBubblesPerSecond, 0.0, 100.0),
                c.getDouble("particles.gravity", 900.0, 0.0, 10000.0),
                c.getInt("particles.max", 2000, 0, 100000),
                c.getColorOrAuto("water.colorTop", t.iTop),
                c.getColorOrAuto("water.colorBottom", t.iBottom),
                c.getColorOrAuto("water.colorBack", t.iBack),
                c.getColorOrAuto("water.colorCrest", t.iCrest),
                c.getColorOrAuto("water.colorHighlight", t.iHighlight),
                c.getColorOrAuto("water.colorDrop", t.iDrop),
                c.getColorOrAuto("water.colorBubble", t.iBubble),
                c.getColorOrAuto("water.colorBubbleFill", t.iBubbleFill),
                Math.min(fMinRadius, fMaxRadius),
                Math.max(fMinRadius, fMaxRadius),
                c.getDoubleOrAuto("water.bubbleSpeed", t.fBubbleSpeed, 0.05, 10.0),
                c.getBooleanOrAuto("water.bubblesOnTop", t.bBubblesOnTop),
                c.getDouble("water.sinkTime", 3.0, 0.1, 60.0),
                c.getDouble("water.drag", 4.0, 0.0, 50.0),
                c.getDouble("water.buoyancy", 0.7, 0.0, 1.5),
                c.getDouble("water.sinkBubblesPerSecond", 6.0, 0.0, 100.0),
                c.getDoubleOrAuto("water.lightReach", t.fLightReach, 0.0, 2000.0),
                c.getBooleanOrAuto("water.bubbleFlames", t.bBubbleFlames),
                c.getDoubleOrAuto("water.ambientSpeed", t.fAmbientSpeed, 0.0, 10.0));
    }
}
