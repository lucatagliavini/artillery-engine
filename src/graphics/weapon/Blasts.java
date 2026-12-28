package graphics.weapon;

import core.config.ConfigLoader;
import core.log.Log;
import core.log.LogCategory;
import graphics.Texture;
import graphics.puppet.PuppetParts;
import graphics.puppet.PuppetParts.Sprite;
import graphics.renderer2d.Renderer2D;
import graphics.sprite.SpriteCutter;
import graphics.sprite.SpriteCutter.Cut;
import resources.TextureLoader;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**********************************************************************************************
 * Animazioni delle esplosioni in corso, da weapons/esplosioni/&lt;id&gt;/ (fotogrammi in fila, condivisi tra le armi). Si
 * disegnano sotto le particelle. Uno stile senza immagine non si anima: restano le particelle.
 */
public final class Blasts {

    /** Quanto il fotogramma piu' largo esce dal centro, in raggi del cratere. */
    public static final double REACH = 1.3;
    /** Raggio (px) per cui sono preparate le immagini. */
    public static final double REFERENCE_RADIUS = 40.0;

    /** @param frames fotogrammi per misura (PuppetParts.LEVELS) */
    private record Style(List<List<Sprite>> frames, double frameTime) {
        int count() {
            return this.frames.getFirst().size();
        }
    }

    private record Blast(Style style, double x, double y, double radius, double start) {}

    private final Path mRoot;
    private final double fFigureHeight;
    private final Map<String, Style> mStyles = new HashMap<>();
    private final List<Blast> mBlasts = new ArrayList<>();


    /**
     * @param mRoot cartella delle armi
     * @param fFigureHeight altezza di un personaggio nel mondo (px)
     */
    public Blasts(Path mRoot, double fFigureHeight) {
        this.mRoot = mRoot;
        this.fFigureHeight = fFigureHeight;
    }

    /** Legge subito uno stile, cosi' la prima esplosione non rallenta la partita; vuoto = niente da leggere. */
    public void preload(String mStyle) {
        if (!mStyle.isEmpty()) this.style(mStyle);
    }

    /** @param mStyle id in esplosioni/; vuoto = nessuna animazione */
    public void add(String mStyle, double x, double y, double fRadius, double fTime) {
        if (mStyle.isEmpty()) return;
        Style s = this.style(mStyle);
        if (s.count() > 0) this.mBlasts.add(new Blast(s, x, y, fRadius, fTime));
    }

    /** Toglie le animazioni finite. */
    public void prune(double fTime) {
        this.mBlasts.removeIf(b -> frame(b, fTime) < 0);
    }

    public void clear() {
        this.mBlasts.clear();
    }

    public int size() {
        return this.mBlasts.size();
    }

    /** Fotogramma dell'esplosione i; -1 se finita. */
    public int frame(int i, double fTime) {
        return frame(this.mBlasts.get(i), fTime);
    }

    /** Fotogrammi di uno stile a una misura, per un cratere di REFERENCE_RADIUS. */
    public List<Sprite> sprites(String mStyle, int nLevel) {
        return this.style(mStyle).frames().get(nLevel);
    }

    /** @param fZoom pixel dello schermo per px del mondo */
    public void draw(Renderer2D g, double fZoom, double fTime) {
        this.prune(fTime);
        for (Blast b : this.mBlasts) {
            double k = b.radius() / REFERENCE_RADIUS;
            Sprite s = b.style().frames().get(PuppetParts.levelFor(this.fFigureHeight * fZoom * k)).get(frame(b, fTime));
            g.pushTransform();
            g.translate(b.x(), b.y());
            g.scale(s.scale() * k, s.scale() * k);
            g.drawTexture(s.texture(), -s.pivotX(), -s.pivotY());
            g.popTransform();
        }
    }

    private static int frame(Blast b, double fTime) {
        int n = (int) Math.max(0, (fTime - b.start()) / b.style().frameTime());
        return n < b.style().count() ? n : -1;
    }

    private Style style(String mId) {
        return this.mStyles.computeIfAbsent(mId, this::load);
    }

    private Style load(String mId) {
        Path mFolder = this.mRoot.resolve("esplosioni").resolve(mId);
        double fFrameTime = ConfigLoader.load(mFolder.resolve("esplosione.properties")).getDouble("frames.time", 0.05, 0.01, 1.0);
        Texture mSheet = TextureLoader.readOptional(mFolder.resolve("esplosione.png"));
        List<Cut> mCuts = mSheet == null ? List.of() : SpriteCutter.pieces(mSheet);
        if (mCuts.isEmpty()) Log.warn(LogCategory.RENDER, "Esplosione '" + mId + "' senza esplosione.png: solo particelle");
        else Log.info(LogCategory.RENDER, "Esplosione '" + mId + "': " + mCuts.size() + " fotogrammi da " + fFrameTime + " s");
        int nWidest = mCuts.stream().mapToInt(c -> c.texture().getWidth()).max().orElse(1);
        List<List<Sprite>> mFrames = new ArrayList<>();
        for (int i = 0; i < PuppetParts.LEVELS.length; i++) mFrames.add(new ArrayList<>());
        for (Cut c : mCuts) {
            Texture t = c.texture();
            Sprite[] s = WeaponSprites.levels(t, t.getWidth() / 2.0, t.getHeight() / 2.0, 2 * REACH * REFERENCE_RADIUS / nWidest, this.fFigureHeight);
            for (int i = 0; i < s.length; i++) mFrames.get(i).add(s[i]);
        }
        return new Style(mFrames, fFrameTime);
    }
}
