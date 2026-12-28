package effects.climate;

import core.config.ConfigLoader;
import core.log.Log;
import core.log.LogCategory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**********************************************************************************************
 * Un clima come descritto da resources/climates/&lt;id&gt;/clima.properties: cosa vola nell'aria e come sono le folate.
 * @param id nome della cartella; vuoto = nessun clima
 */
public record ClimateDef(String id, List<Element> elements, Gusts gusts) {

    private static final String PROPERTIES = "clima.properties";
    private static final String ID = "[A-Za-z0-9_-]+";
    /** Aria vuota. */
    public static final ClimateDef NONE = new ClimateDef("", List.of(), new Gusts(10, 20, 0.5, 1.0));

    /**
     * Un tipo di elemento.
     * @param image foglio 3x3 nella cartella del clima; vuoto = sfumatura generata
     * @param calm quanti se ne vedono senza vento
     * @param strong quanti al massimo, col vento piu' forte e una folata
     * @param sizeMin diametro minimo (px virtuali)
     * @param fall velocita' di caduta (px/s); negativa = sale
     * @param wind velocita' orizzontale col vento al massimo (px/s)
     * @param sway ampiezza dell'ondeggiamento (px)
     * @param spin rotazione (giri/s)
     * @param stretch 0 = sempre tondo, 1 = lungo il triplo alla velocita' massima
     * @param glow luce additiva, disegnata sopra il buio
     */
    public record Element(String id, String image, int color, int calm, int strong, double sizeMin, double sizeMax,
                          double fall, double wind, double sway, double spin, double stretch, double opacity, boolean glow) {
    }

    /**
     * Folate.
     * @param everyMin attesa minima tra due folate (s), con everyMax
     * @param width larghezza della fascia (schermi)
     * @param speed quante volte piu' veloci vanno gli elementi nel mezzo
     */
    public record Gusts(double everyMin, double everyMax, double width, double speed) {
    }


    /** Legge un clima; id vuoto = NONE, clima inesistente o id non valido = NONE con ERROR. */
    public static ClimateDef load(Path mRoot, String mId) {
        if (mId.isEmpty()) return NONE;
        Path mFile = mRoot.resolve(mId.matches(ID) ? mId : "").resolve(PROPERTIES);
        if (!mId.matches(ID) || !Files.isRegularFile(mFile)) {
            Log.error(LogCategory.CONFIG, "Clima '" + mId + "' inesistente in '" + mRoot + "': nessun clima");
            return NONE;
        }
        ConfigLoader c = ConfigLoader.load(mFile);
        List<Element> mElements = new ArrayList<>();
        for (String mName : c.getString("elements", "").split(",")) {
            String mElement = mName.trim();
            if (mElement.matches(ID)) mElements.add(element(c, mId, mElement));
            else Log.error(LogCategory.CONFIG, "Clima '" + mId + "': nome di elemento non valido '" + mElement + "'");
        }
        double fEvery = c.getDouble("gust.everyMin", 8.0, 0.5, 600.0);
        Gusts g = new Gusts(fEvery, atLeast(mId, "gust.everyMax", c.getDouble("gust.everyMax", 18.0, 0.5, 600.0), fEvery),
                c.getDouble("gust.width", 0.6, 0.1, 3.0), c.getDouble("gust.speed", 1.6, 1.0, 5.0));
        c.effectiveValues().forEach((mKey, mValue) -> Log.info(LogCategory.CONFIG, "climate " + mId + " " + mKey + " = " + mValue));
        return new ClimateDef(mId, List.copyOf(mElements), g);
    }

    private static Element element(ConfigLoader c, String mClimate, String e) {
        int nCalm = c.getInt(e + ".count.calm", 40, 0, 2000);
        int nStrong = (int) atLeast(mClimate, e + ".count.strong", c.getInt(e + ".count.strong", 200, 0, 2000), nCalm);
        double fMin = c.getDouble(e + ".size.min", 1.5, 0.5, 64.0);
        double fMax = atLeast(mClimate, e + ".size.max", c.getDouble(e + ".size.max", 3.0, 0.5, 64.0), fMin);
        return new Element(e, image(mClimate, e, c.getString(e + ".image", "")), c.getColor(e + ".color", 0xFFFFFFFF), nCalm, nStrong, fMin, fMax,
                c.getDouble(e + ".fall", 20.0, -500.0, 500.0), c.getDouble(e + ".wind", 400.0, 0.0, 3000.0),
                c.getDouble(e + ".sway", 0.0, 0.0, 200.0), c.getDouble(e + ".spin", 0.0, 0.0, 10.0),
                c.getDouble(e + ".stretch", 0.0, 0.0, 5.0), c.getDouble(e + ".opacity", 1.0, 0.0, 1.0), c.getBoolean(e + ".glow", false));
    }

    /** Solo il nome di un file in questa cartella: altro = ERROR e sfumatura generata. */
    private static String image(String mClimate, String e, String mName) {
        if (mName.isEmpty() || mName.matches("[A-Za-z0-9_-]+\\.[A-Za-z0-9]+")) return mName;
        Log.error(LogCategory.CONFIG, "Clima '" + mClimate + "': " + e + ".image=" + mName + " non e' un nome di file valido, uso una sfumatura");
        return "";
    }

    private static double atLeast(String mClimate, String mKey, double fValue, double fMin) {
        if (fValue >= fMin) return fValue;
        Log.error(LogCategory.CONFIG, "Clima '" + mClimate + "': " + mKey + "=" + fValue + " sotto il minimo, uso " + fMin);
        return fMin;
    }
}
