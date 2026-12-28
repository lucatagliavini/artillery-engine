package resources;

import core.log.Log;
import core.log.LogCategory;

import graphics.Texture;
import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**************************************************************************
 * TextureLoader gestisce il caricamento e la cache delle texture.
 * Supporta formati PNG, JPG, BMP, GIF tramite JavaFX Image.
 */
public class TextureLoader {

    // Cache delle texture già caricate (per evitare di ricaricare):
    private static final Map<String, Texture> mTextureCache = new HashMap<>();

    // Path base per le risorse:
    private static String BASE_RESOURCES_PATH = "resources/textures/";
    private static final String BACKGROUNDS_PATH = "resources/backgrounds/";
    private static final String CHARACTERS_PATH = "resources/characters/";


    /** Carica una texture da file con caching automatico. */
    public static Texture loadTexture(String filename) {
        // Verifica se è già in cache:
        if (mTextureCache.containsKey(filename)) {
            Log.info(LogCategory.RENDER, "Texture '" + filename + "' loaded from cache.");
            return mTextureCache.get(filename);
        }

        // Carica la texture:
        Texture texture = loadTextureFromFile(filename);

        // Salva in cache se caricata con successo:
        if (texture != null) {
            mTextureCache.put(filename, texture);
            Log.info(LogCategory.RENDER, "Texture '" + filename + "' loaded and cached.");
        } else {
            Log.error(LogCategory.RENDER, "Failed to load texture '" + filename + "'.");
        }

        return texture;
    }

    /** Carica uno sfondo da resources/backgrounds/ (senza cache: ne serve uno per mappa). */
    public static Texture loadBackground(String filename) {
        return loadFromPath(BACKGROUNDS_PATH + filename);
    }

    /**
     * Legge un foglio da resources/characters/, senza cache: null con un WARN se manca. Non tocca la cache delle
     * texture, quindi si puo' chiamare da piu' thread (i pezzi dei personaggi si costruiscono in parallelo).
     */
    public static Texture readCharacterSheet(String filename) {
        String path = CHARACTERS_PATH + filename;
        if (new File(path).exists() || TextureLoader.class.getClassLoader().getResource(path) != null) return loadFromPath(path);
        Log.warn(LogCategory.RENDER, "Foglio '" + path + "' assente: uso il manichino");
        return null;
    }

    /** Come readCharacterSheet, con cache (anche dei fogli assenti: un solo WARN). Da un thread solo. */
    public static Texture loadCharacterSheet(String filename) {
        String path = CHARACTERS_PATH + filename;
        if (mTextureCache.containsKey(path)) return mTextureCache.get(path);
        Texture texture = readCharacterSheet(filename);
        mTextureCache.put(path, texture);
        return texture;
    }

    /** Legge un'immagine facoltativa, senza cache; null, senza avvisi, se il file non c'e'. */
    public static Texture readOptional(Path mFile) {
        return Files.isRegularFile(mFile) ? loadFromPath(mFile.toString()) : null;
    }

    /** Carica una texture da file senza usare la cache. */
    public static Texture loadTextureFromFile(String filename) {
        return loadFromPath(BASE_RESOURCES_PATH + filename);
    }

    private static Texture loadFromPath(String filename) {
        try {
            // Prova prima con path relativo:
            File file = new File(filename);
            InputStream inputStream;

            if (file.exists()) {
                inputStream = new FileInputStream(file);
            } else {
                // Prova con classpath resource:
                inputStream = TextureLoader.class.getClassLoader()
                    .getResourceAsStream(filename);
                
                if (inputStream == null) {
                    Log.error(LogCategory.RENDER, "File not found: " + filename);
                    return null;
                }
            }

            // Carica l'immagine con JavaFX:
            Image image = new Image(inputStream);

            // Verifica che l'immagine sia caricata:
            if (image.isError()) {
                Log.error(LogCategory.RENDER, "Failed to load image: " + filename);
                return null;
            }

            // Converti Image in Texture:
            Texture texture = convertImageToTexture(image);
            inputStream.close();

            return texture;

        } catch (FileNotFoundException e) {
            Log.error(LogCategory.RENDER, "File not found: " + filename);
            e.printStackTrace();
            return null;
        } catch (Exception e) {
            Log.error(LogCategory.RENDER, "Failed to load texture: " + filename);
            e.printStackTrace();
            return null;
        }
    }

    /** Converte una JavaFX Image in una Texture. */
    private static Texture convertImageToTexture(Image image) {
        int width = (int) image.getWidth();
        int height = (int) image.getHeight();

        // Crea la texture:
        Texture texture = new Texture(width, height);

        // Usa PixelReader per leggere i pixel:
        PixelReader pixelReader = image.getPixelReader();

        // Copia i pixel:
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                // Leggi il colore ARGB:
                int argb = pixelReader.getArgb(x, y);
                texture.setPixel(x, y, argb);
            }
        }

        return texture;
    }

    /** Crea una texture procedurale checkerboard (per testing). */
    public static Texture createCheckerboard(int width, int height, int tileSize) {
        Texture texture = new Texture(width, height);

        int color1 = 0xffdddddd;  // Grigio chiaro
        int color2 = 0xff444444;  // Grigio scuro

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int tx = x / tileSize;
                int ty = y / tileSize;
                int color = ((tx + ty) % 2 == 0) ? color1 : color2;
                texture.setPixel(x, y, color);
            }
        }

        return texture;
    }

    /** Crea una texture procedurale a strisce verticali (per testing). */
    public static Texture createStripes(int width, int height, int stripeWidth, 
                                        int color1, int color2) {
        Texture texture = new Texture(width, height);

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int color = ((x / stripeWidth) % 2 == 0) ? color1 : color2;
                texture.setPixel(x, y, color);
            }
        }

        return texture;
    }

    /** Crea una texture procedurale con gradiente (per testing). */
    public static Texture createGradient(int width, int height, 
                                         int colorStart, int colorEnd) {
        Texture texture = new Texture(width, height);

        // Estrai componenti dei colori:
        int r1 = (colorStart >> 16) & 0xFF;
        int g1 = (colorStart >> 8) & 0xFF;
        int b1 = colorStart & 0xFF;

        int r2 = (colorEnd >> 16) & 0xFF;
        int g2 = (colorEnd >> 8) & 0xFF;
        int b2 = colorEnd & 0xFF;

        for (int y = 0; y < height; y++) {
            // Interpolazione verticale:
            float t = (float) y / (float) height;
            int r = (int) (r1 + t * (r2 - r1));
            int g = (int) (g1 + t * (g2 - g1));
            int b = (int) (b1 + t * (b2 - b1));
            int color = 0xff000000 | (r << 16) | (g << 8) | b;

            for (int x = 0; x < width; x++) {
                texture.setPixel(x, y, color);
            }
        }

        return texture;
    }

    /** Crea una texture procedurale con pattern a diamanti (per floor). */
    public static Texture createDiamondPattern(int width, int height, int diamondSize,
                                               int color1, int color2) {
        Texture texture = new Texture(width, height);

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                // Distanza Manhattan (somma delle coordinate modulo diamondSize)
                int dx = x % diamondSize;
                int dy = y % diamondSize;
                
                // Calcola se il pixel è nella parte scura o chiara del diamante
                int sum = dx + dy;
                int color = (sum < diamondSize) ? color1 : color2;
                
                texture.setPixel(x, y, color);
            }
        }

        return texture;
    }

    /** Pulisce la cache delle texture. */
    public static void clearCache() {
        mTextureCache.clear();
        Log.info(LogCategory.RENDER, "Texture cache cleared.");
    }

    /** Rimuove una texture specifica dalla cache. */
    public static void removeFromCache(String filename) {
        if (mTextureCache.remove(filename) != null) {
            Log.info(LogCategory.RENDER, "Texture '" + filename + "' removed from cache.");
        }
    }

    /** Restituisce il numero di texture in cache. */
    public static int getCacheSize() {
        return mTextureCache.size();
    }

    /** Imposta il path base per le risorse. */
    public static void setBasePath(String path) {
        BASE_RESOURCES_PATH = path;
        Log.info(LogCategory.RENDER, "Resources base path set to: " + path);
    }

    /** Restituisce il path base delle risorse. */
    public static String getBasePath() {
        return BASE_RESOURCES_PATH;
    }
}
