package effects.climate;

import core.log.Log;
import core.log.LogCategory;
import effects.ParticleSprites;
import effects.climate.ClimateDef.Element;
import graphics.Texture;
import resources.TextureLoader;

import java.nio.file.Path;
import java.util.IdentityHashMap;
import java.util.Map;

/**********************************************************************************************
 * Immagini degli elementi dei climi, premoltiplicate come quelle delle particelle: alpha pieno = corpo opaco, alpha 0 con
 * colore = luce additiva. Senza foglio si usa un dischetto dal bordo morbido.
 */
public final class ClimateSprites {

    /** Lato di uno sprite (px): gli elementi sono piccoli. */
    public static final int SIZE = 32;
    /** Parte del raggio del tutto piena; oltre sfuma. */
    private static final double SOLID = 0.45;
    /** Quanto sono piu' scure le parti scure di un foglio. */
    private static final double SHADE = 0.45;


    private ClimateSprites() {
    }

    /** Sprite di tutti gli elementi di un clima. */
    public static Map<Element, Texture[]> loadAll(Path mRoot, ClimateDef d) {
        Map<Element, Texture[]> mOut = new IdentityHashMap<>();
        for (Element e : d.elements()) mOut.put(e, load(mRoot.resolve(d.id()), e));
        return mOut;
    }

    /** Varianti di un elemento: nove dal foglio 3x3 (bianco su nero), oppure una generata. */
    public static Texture[] load(Path mFolder, Element e) {
        if (e.image().isEmpty()) return new Texture[]{dot(e.color(), e.glow())};
        Texture mSheet = TextureLoader.readOptional(mFolder.resolve(e.image()));
        if (mSheet == null) {
            Log.warn(LogCategory.RENDER, "Immagine del clima assente: '" + mFolder.resolve(e.image()) + "', uso una sfumatura");
            return new Texture[]{dot(e.color(), e.glow())};
        }
        Texture[] mSprites = ParticleSprites.fromSheet(mSheet, scale(e.color(), SHADE), e.color(), e.glow() ? 0.0 : 1.0);
        for (int i = 0; i < mSprites.length; i++) mSprites[i] = reduce(mSprites[i]);
        return mSprites;
    }

    private static Texture dot(int iColor, boolean bGlow) {
        Texture t = new Texture(SIZE, SIZE);
        double fHalf = SIZE / 2.0;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                double d = Math.hypot(x + 0.5 - fHalf, y + 0.5 - fHalf) / fHalf;
                double w = Math.max(0, Math.min(1, (1 - d) / (1 - SOLID)));
                t.setPixel(x, y, (bGlow ? 0 : (int) Math.round(255 * w) << 24) | scale(iColor, w));
            }
        }
        return t;
    }

    /** Colore RGB, senza alpha, moltiplicato per w. */
    private static int scale(int iColor, double w) {
        int r = (int) Math.round(((iColor >> 16) & 0xFF) * w), g = (int) Math.round(((iColor >> 8) & 0xFF) * w);
        return r << 16 | g << 8 | (int) Math.round((iColor & 0xFF) * w);
    }

    /** Da ParticleSprites.SIZE a SIZE: ogni pixel e' la media del suo quadrato, canale per canale. */
    private static Texture reduce(Texture t) {
        int k = ParticleSprites.SIZE / SIZE;
        Texture mOut = new Texture(SIZE, SIZE);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int[] mSum = new int[4];
                for (int i = 0; i < k * k; i++) {
                    int c = t.getPixel(x * k + i % k, y * k + i / k);
                    for (int n = 0; n < 4; n++) mSum[n] += (c >>> (24 - 8 * n)) & 0xFF;
                }
                int c = 0;
                for (int n = 0; n < 4; n++) c = c << 8 | Math.round((float) mSum[n] / (k * k));
                mOut.setPixel(x, y, c);
            }
        }
        return mOut;
    }
}
