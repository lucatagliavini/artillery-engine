package graphics.weapon;

import core.log.Log;
import core.log.LogCategory;
import game.weapon.PlaneDef;
import game.weapon.WeaponDef;
import game.weapon.WeaponParams;
import graphics.Texture;
import graphics.puppet.PuppetParts;
import graphics.puppet.PuppetParts.Sprite;
import graphics.sprite.SpriteCutter;
import graphics.sprite.SpriteCutter.Cut;
import resources.TextureLoader;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**********************************************************************************************
 * Immagini di un'arma alle stesse misure dei personaggi (PuppetParts.LEVELS): arma impugnata, proiettile, fiammata.
 * Tutte guardano a destra e hanno la stessa scala, data da size = lunghezza dell'arma nel mondo. Cio' che manca diventa
 * un disegno provvisorio. Negli Sprite il perno e' in pixel della texture e scale in px del mondo per pixel.
 */
public final class WeaponSprites {

    private static final String WEAPON = "arma.png", PROJECTILE = "proiettile.png", FLASH = "sparo.png", PLANE = "velivolo.png";
    /** Disegni provvisori: colore, bordo e misure in pixel. */
    private static final int COLOR = 0xFF5A6472, OUTLINE = 0xFF4A2008;
    private static final int BLANK_WIDTH = 220, BLANK_HEIGHT = 70, BLANK_BORDER = 12;

    private final Sprite[] mWeapon;
    private final Sprite[] mProjectile;
    /** Per misura, i fotogrammi in ordine. */
    private final List<List<Sprite>> mFlash;
    private final boolean bLeavesHand;
    private final double fBarrel;
    private final double fMuzzleY;


    private WeaponSprites(Sprite[] mWeapon, Sprite[] mProjectile, List<List<Sprite>> mFlash, boolean bLeavesHand, double fBarrel, double fMuzzleY) {
        this.mWeapon = mWeapon;
        this.mProjectile = mProjectile;
        this.mFlash = mFlash;
        this.bLeavesHand = bLeavesHand;
        this.fBarrel = fBarrel;
        this.fMuzzleY = fMuzzleY;
    }

    /** @param fFigureHeight altezza di un personaggio nel mondo (px) */
    public static WeaponSprites load(WeaponDef d, double fFigureHeight) {
        Cut mCut = cut(d.folder().resolve(WEAPON));
        // I punti in configurazione valgono per l'immagine vera; in quella provvisoria impugnatura dietro e bocca davanti.
        Texture mImage = mCut == null ? blank() : mCut.texture();
        double fGripX = mCut == null ? BLANK_WIDTH * 0.25 : d.gripX() - mCut.x();
        double fGripY = mCut == null ? BLANK_HEIGHT * 0.7 : d.gripY() - mCut.y();
        double fMuzzleX = mCut == null ? BLANK_WIDTH : d.muzzleX() - mCut.x();
        double fMuzzleY = mCut == null ? BLANK_HEIGHT * 0.3 : d.muzzleY() - mCut.y();
        double k = d.size() / mImage.getWidth();

        Cut mShot = cut(d.folder().resolve(PROJECTILE));
        Texture t = mShot == null ? ball() : mShot.texture();

        List<List<Sprite>> mFlash = new ArrayList<>();
        for (int i = 0; i < PuppetParts.LEVELS.length; i++) mFlash.add(new ArrayList<>());
        Texture mFrames = TextureLoader.readOptional(d.folder().resolve(FLASH));
        if (mFrames != null) {
            for (Cut c : SpriteCutter.pieces(mFrames)) {
                Sprite[] mFrame = levels(c.texture(), 0, c.texture().getHeight() / 2.0, k, fFigureHeight);
                for (int i = 0; i < mFrame.length; i++) mFlash.get(i).add(mFrame[i]);
            }
        }
        Log.info(LogCategory.RENDER, "Immagini dell'arma '" + d.id() + "': " + (mCut == null ? "provvisoria" : "arma")
                + (mShot == null ? "" : ", proiettile") + (mFrames == null ? "" : ", fiammata da " + mFlash.getFirst().size()));
        return new WeaponSprites(levels(mImage, fGripX, fGripY, k, fFigureHeight),
                levels(t, t.getWidth() / 2.0, t.getHeight() / 2.0, k, fFigureHeight), mFlash,
                d.params() instanceof WeaponParams.Thrown && mFrames == null, (fMuzzleX - fGripX) * k, (fMuzzleY - fGripY) * k);
    }

    /**
     * Velivolo di un'incursione, col perno al centro.
     * @param mRoot cartella delle armi
     */
    public static Sprite[] plane(Path mRoot, PlaneDef p, double fFigureHeight) {
        Cut mCut = cut(mRoot.resolve("velivoli").resolve(p.id()).resolve(PLANE));
        Texture t = mCut == null ? blank() : mCut.texture();
        return levels(t, t.getWidth() / 2.0, t.getHeight() / 2.0, p.size() / t.getWidth(), fFigureHeight);
    }

    /** Arma impugnata, col perno nell'impugnatura. */
    public Sprite arma(int nLevel) {
        return this.mWeapon[nLevel];
    }

    /** Proiettile, col perno al centro. */
    public Sprite proiettile(int nLevel) {
        return this.mProjectile[nLevel];
    }

    /** Fotogrammi della fiammata, attaccati alla bocca col lato sinistro; vuota se l'arma non ne ha. */
    public List<Sprite> sparo(int nLevel) {
        return this.mFlash.get(nLevel);
    }

    /** Vero se si lancia l'arma stessa (granata): lanciata e senza fiammata. Un lanciatore resta in mano. */
    public boolean leavesHand() {
        return this.bLeavesHand;
    }

    /** Distanza in avanti dalla mano alla bocca (px nel mondo). */
    public double barrel() {
        return this.fBarrel;
    }

    /** Quota della bocca rispetto alla mano con l'arma in orizzontale (px nel mondo, negativa = piu' in alto). */
    public double muzzleY() {
        return this.fMuzzleY;
    }

    /** Immagine ritagliata dal magenta; null se il file non c'e' o e' vuoto. */
    private static Cut cut(Path mFile) {
        Texture t = TextureLoader.readOptional(mFile);
        return t == null ? null : SpriteCutter.trim(t, 0, 0, t.getWidth(), t.getHeight());
    }

    /** @param k px del mondo per pixel dell'immagine */
    private static Sprite[] levels(Texture t, double fPivotX, double fPivotY, double k, double fFigureHeight) {
        Sprite[] mOut = new Sprite[PuppetParts.LEVELS.length];
        for (int i = 0; i < mOut.length; i++) {
            double fPerPixel = PuppetParts.LEVELS[i] / fFigureHeight, f = k * fPerPixel;
            // SpriteCutter.scaled lascia 1 px attorno.
            mOut[i] = new Sprite(SpriteCutter.scaled(t, f, f), 1 + fPivotX * f, 1 + fPivotY * f, 1 / fPerPixel);
        }
        return mOut;
    }

    private static Texture blank() {
        Texture t = new Texture(BLANK_WIDTH, BLANK_HEIGHT);
        for (int y = 0; y < BLANK_HEIGHT; y++) {
            for (int x = 0; x < BLANK_WIDTH; x++) {
                boolean bEdge = Math.min(Math.min(x, y), Math.min(BLANK_WIDTH - 1 - x, BLANK_HEIGHT - 1 - y)) < BLANK_BORDER;
                t.setPixel(x, y, bEdge ? OUTLINE : COLOR);
            }
        }
        return t;
    }

    private static Texture ball() {
        Texture t = new Texture(BLANK_HEIGHT, BLANK_HEIGHT);
        double r = BLANK_HEIGHT / 2.0;
        for (int y = 0; y < BLANK_HEIGHT; y++) {
            for (int x = 0; x < BLANK_HEIGHT; x++) {
                double d = Math.hypot(x + 0.5 - r, y + 0.5 - r);
                if (d <= r) t.setPixel(x, y, d > r - BLANK_BORDER ? OUTLINE : COLOR);
            }
        }
        return t;
    }
}
