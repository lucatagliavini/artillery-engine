package graphics.ui;

import core.log.Log;
import core.log.LogCategory;
import javafx.scene.text.Font;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Aspetto comune di HUD e menu: colori (ARGB), margini e font. */
public final class UiStyle {

    public static final int PANEL = 0xC01E2430, BORDER = 0xFF4A2008, TEXT = 0xFFFFF4DC, WARNING = 0xFFFFC23C, BAR_EMPTY = 0xFF3A4150;
    /** Orologio: fondo, segmenti accesi, segmenti accesi quando il tempo sta per finire. */
    public static final int LCD_BACK = 0xFF9DB08A, LCD_ON = 0xFF1C2418, LCD_LOW = 0xFFB3261E;
    /** Distanza dai bordi dello schermo e arrotondamento dei pannelli (px virtuali). */
    public static final double MARGIN = 14, ARC = 14;

    /** Risoluzione virtuale per cui sono pensate le posizioni; con un'altra tutto si scala (UiDraw.push). */
    public static final double WIDTH = 1280, HEIGHT = 720;

    private static final Path FONTS = Path.of("resources", "fonts");
    private static final Path TEXT_FONT = FONTS.resolve("LilitaOne.ttf"), SYMBOL_FONT = FONTS.resolve("Baloo2.ttf"),
            CLOCK_FONT = FONTS.resolve("DSEG7Classic-BoldItalic.ttf");

    private record Key(Path file, double size) {}

    private static final Map<Key, Font> CACHE = new HashMap<>();
    /** File gia' segnalati nel log. */
    private static final Set<Path> MISSING = new HashSet<>();


    private UiStyle() {
    }

    /** Titoli e testi. */
    public static Font text(double fSize) {
        return cached(TEXT_FONT, fSize);
    }

    /** Solo per ∞, che al font dei testi manca. */
    public static Font symbol(double fSize) {
        return cached(SYMBOL_FONT, fSize);
    }

    /** Cifre a sette segmenti. */
    public static Font clock(double fSize) {
        return cached(CLOCK_FONT, fSize);
    }

    /** Font da file; se manca quello di sistema, con un ERROR la prima volta. */
    public static Font load(Path mFile, double fSize) {
        Font f = Font.loadFont(mFile.toUri().toString(), fSize);
        if (f != null) return f;
        if (MISSING.add(mFile)) Log.error(LogCategory.RENDER, "Carattere non caricato: '" + mFile + "', uso quello di sistema");
        return new Font(fSize);
    }

    private static Font cached(Path mFile, double fSize) {
        return CACHE.computeIfAbsent(new Key(mFile, fSize), k -> load(k.file(), k.size()));
    }
}
