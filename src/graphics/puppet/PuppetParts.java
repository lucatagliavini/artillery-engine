package graphics.puppet;

import core.Settings;
import core.config.CharacterSheet;
import core.config.ConfigLoader;
import core.log.Log;
import core.log.LogCategory;
import graphics.Texture;
import resources.TextureLoader;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**********************************************************************************************
 * Pezzi pronti da disegnare di un personaggio, ritagliati dai fogli della sua scheda e portati alla misura del
 * manichino. Un foglio o una cella che manca diventa il pezzo del manichino, coi vestiti del colore della squadra.
 * L'unita' di misura dello scheletro e' il pixel del foglio del manichino.
 */
public final class PuppetParts {

    /** Pezzi dello scheletro: cella e perno nel manichino, scale di montaggio, quanto li allarga la corporatura. */
    public enum Part {
        HEAD(0, 0, 275, 432, 1.0, 1.0, 0.0),
        TORSO(1, 0, 770, 440, 1.0, 1.0, 1.0),
        UPPER_ARM(2, 0, 1270, 172, 0.90, 0.92, 0.5),
        FOREARM(0, 1, 264, 668, 0.90, 0.88, 0.5),
        THIGH(1, 1, 766, 668, 0.86, 0.88, 1.0),
        SHIN(2, 1, 1233, 638, 0.88, 0.82, 0.5);

        private final int nCol, nRow;
        private final double fPivotX, fPivotY, fScaleX, fScaleY, fBuildPower;

        Part(int nCol, int nRow, double fPivotX, double fPivotY, double fScaleX, double fScaleY, double fBuildPower) {
            this.nCol = nCol;
            this.nRow = nRow;
            this.fPivotX = fPivotX;
            this.fPivotY = fPivotY;
            this.fScaleX = fScaleX;
            this.fScaleY = fScaleY;
            this.fBuildPower = fBuildPower;
        }
    }

    /**
     * Versioni di un pezzo. Disegnando prima i pezzi interi di un arto e poi i loro interni, il contorno sparisce alle
     * giunture e resta solo attorno alla figura.
     */
    public enum Layer {
        FULL,
        /** Senza contorno. */
        CORE,
        /** Senza contorno alla spalla (solo braccio vicino), cosi' si fonde col busto. */
        OPEN
    }

    /** Espressioni, nell'ordine delle celle dei fogli a sei teste. */
    public enum Face {NORMAL, SHOCKED, AIMING, PAIN, JOY, KO}

    /** Immagine di un pezzo: perno in pixel della texture, scale = unita' dello scheletro per pixel. */
    public record Sprite(Texture texture, double pivotX, double pivotY, double scale) {}

    /** Altezza delle teste dei fogli rispetto a quella del manichino (a 1 il collo sporge dal colletto). */
    public static final double HEAD_SCALE = 0.82;
    /** Altezza della figura ferma, con la testa a HEAD_SCALE, in unita' dello scheletro. */
    public static final double FIGURE_HEIGHT = 1043;
    /** Altezze in pixel della figura per cui i pezzi sono pronti. */
    public static final int[] LEVELS = {68, 136, 204, 272, 408};
    /**
     * Pezzi piu' grandi di cosi' rispetto alla figura a schermo: ruotati e rimpiccioliti dal filtro restano nitidi,
     * mentre a misura esatta diventano sfocati. Oltre il doppio il filtro salterebbe dei pixel.
     */
    private static final double OVERSAMPLE = 1.6;
    public static final String MANNEQUIN = "base/mannequin.png";

    private static final int OUTLINE = 0xFF4A2008;
    /** Spessore del contorno nei fogli (9 px) piu' la sfumatura verso il colore. */
    private static final double OUTLINE_WIDTH = 10;
    /** Fin dove il braccio vicino e' senza contorno sotto la spalla, in pixel del manichino. */
    private static final double SHOULDER_OPEN = 70;
    /** Verso cui vanno i pantaloni piu' scuri e piu' chiari della maglia. */
    private static final int DARK = 0xFF2B2A33, LIGHT = 0xFFF5E8D0;
    /** Pugno rispetto al perno dell'avambraccio, in pixel del manichino: centro, poi angolo e misura dei tre dischi. */
    private static final double FIST_X = -2, FIST_Y = 212;
    private static final double[][] FIST = {{-64, -62, 128, 124}, {-54, -52, 108, 104}, {-54, -52, 96, 92}};

    /** Pezzo a piena risoluzione: perno e scale (unita' dello scheletro per pixel) ancora distinte sui due assi. */
    private record Raw(Texture texture, double pivotX, double pivotY, double scaleX, double scaleY) {}

    /** Riga di kits.properties: vestito nel ciano chiave da colorare, pezzi con pelle nuda. */
    private record Kit(boolean team, Set<Part> skin) {}

    private record Key(Part part, Layer layer, boolean far) {}

    private final Map<Key, Sprite[]> mSprites = new HashMap<>();
    private final Map<Face, Sprite[]> mFaces = new EnumMap<>(Face.class);

    private PuppetParts() {
    }

    /** Pezzi dai fogli in resources/characters e dai kit della configurazione. */
    public static PuppetParts build(CharacterSheet c, int iTeamColor) {
        return build(c, iTeamColor, TextureLoader::loadCharacterSheet, Settings.kits());
    }

    /** Come sopra, con i fogli presi da mSheets (percorso → foglio, null se manca). */
    public static PuppetParts build(CharacterSheet c, int iTeamColor, Function<String, Texture> mSheets, ConfigLoader mKits) {
        Texture mMold = mSheets.apply(MANNEQUIN);
        if (mMold == null) throw new IllegalStateException("Manca il foglio del manichino: " + MANNEQUIN);
        PuppetParts p = new PuppetParts();

        Part[] mTopParts = {Part.TORSO, Part.UPPER_ARM, Part.FOREARM};
        Texture mTop = load(mSheets, "tops", c.top());
        int nRow = Math.max(0, "12".indexOf(variant(c.top())));
        Kit mKit = kit(mKits, "top." + c.top());
        for (int i = 0; i < mTopParts.length; i++) {
            PartSheet.Piece mPiece = (mTop == null) ? null : PartSheet.piece(mTop, 3, 2, i, nRow);
            p.add(mTopParts[i], mPiece, mMold, c, iTeamColor, mKit);
        }

        Part[] mBottomParts = {Part.THIGH, Part.SHIN};
        Texture mBottom = load(mSheets, "bottoms", c.bottom());
        int nOutfit = Math.max(0, "ABCD".indexOf(variant(c.bottom())));
        mKit = kit(mKits, "bottom." + c.bottom());
        int iBottom = tone(iTeamColor, c.bottomTone());
        for (int i = 0; i < mBottomParts.length; i++) {
            PartSheet.Piece mPiece = (mBottom == null) ? null
                    : PartSheet.piece(mBottom, 4, 2, nOutfit % 2 * 2 + i, nOutfit / 2);
            p.add(mBottomParts[i], mPiece, mMold, c, iBottom, mKit);
        }

        p.addHeads(c.head().isEmpty() ? null : mSheets.apply("heads/" + c.head() + ".png"), mMold, c);
        return p;
    }

    public Sprite get(Part mPart, boolean bFar, int nLevel) {
        return this.get(mPart, Layer.FULL, bFar, nLevel);
    }

    /** Busto e testa hanno solo FULL; OPEN esiste solo per il braccio vicino. */
    public Sprite get(Part mPart, Layer mLayer, boolean bFar, int nLevel) {
        return this.mSprites.get(new Key(mPart, mLayer, bFar))[nLevel];
    }

    public Sprite head(Face mFace, int nLevel) {
        return this.mFaces.get(mFace)[nLevel];
    }

    /** Livello per una figura alta fPixelHeight a schermo: il piu' piccolo grande almeno OVERSAMPLE volte tanto, o l'ultimo. */
    public static int levelFor(double fPixelHeight) {
        for (int i = 0; i < LEVELS.length; i++) {
            if (LEVELS[i] >= fPixelHeight * OVERSAMPLE) return i;
        }
        return LEVELS.length - 1;
    }

    /** Sei teste (3x2) se la fascia tra le due righe e' vuota, altrimenti due (2x1). */
    public static boolean hasSixFaces(Texture mSheet) {
        Texture mBand = PartSheet.key(mSheet, 0, mSheet.getHeight() / 2 - 4, mSheet.getWidth(), 8);
        return Arrays.stream(mBand.getPixels()).allMatch(p -> p >>> 24 < 128);
    }

    // ---- scheda → fogli ----

    /** Variante del riferimento "foglio.variante" (load() scarta quelle non valide). */
    private static String variant(String mRef) {
        return mRef.substring(mRef.lastIndexOf('.') + 1);
    }

    /** Foglio del riferimento "foglio.variante"; null se e' vuoto, scritto male o assente. */
    private static Texture load(Function<String, Texture> mSheets, String mFolder, String mRef) {
        if (mRef.isEmpty()) return null;
        if (!mRef.matches(mFolder.equals("tops") ? ".+\\.[12]" : ".+\\.[A-D]")) {
            Log.warn(LogCategory.RENDER, "Vestito '" + mRef + "' non valido in " + mFolder + ": uso il manichino");
            return null;
        }
        return mSheets.apply(mFolder + "/" + mRef.substring(0, mRef.lastIndexOf('.')) + ".png");
    }

    /** Colore della squadra, piu' scuro (fTone < 0) o piu' chiaro (fTone > 0) e meno acceso. */
    private static int tone(int iTeamColor, double fTone) {
        return PartSheet.blend(0xFF000000 | iTeamColor, fTone < 0 ? DARK : LIGHT, Math.abs(fTone));
    }

    private static Kit kit(ConfigLoader mKits, String mKey) {
        Set<Part> mParts = EnumSet.noneOf(Part.class);
        boolean bTeam = false;
        if (!mKits.has(mKey)) return new Kit(false, mParts);
        for (String mName : mKits.getString(mKey, "").split(",")) {
            switch (mName.trim()) {
                case "team" -> bTeam = true;
                case "torso" -> mParts.add(Part.TORSO);
                case "upper" -> mParts.add(Part.UPPER_ARM);
                case "fore" -> mParts.add(Part.FOREARM);
                case "thigh" -> mParts.add(Part.THIGH);
                case "shin" -> mParts.add(Part.SHIN);
                case "" -> { }
                default -> Log.warn(LogCategory.RENDER, mKey + ": pezzo '" + mName.trim() + "' sconosciuto");
            }
        }
        return new Kit(bTeam, mParts);
    }

    // ---- montaggio ----

    private void add(Part mPart, PartSheet.Piece mPiece, Texture mMoldSheet, CharacterSheet c, int iColor, Kit mKit) {
        PartSheet.Piece mMold = mold(mMoldSheet, mPart);
        Texture t;
        if (mPiece == null) {
            t = PartSheet.tint(mMold.texture(), iColor);
        } else {
            t = mKit.skin().contains(mPart) ? PartSheet.tint(mPiece.texture(), c.skin()) : mPiece.texture();
            if (mKit.team()) t = PartSheet.recolor(t, iColor);
        }
        // Pixel del foglio per pixel del manichino: i pezzi disegnati piu' grandi tornano a misura.
        double k = (double) t.getHeight() / mMold.texture().getHeight();
        double fPivotX = t.getWidth() / 2.0 + (mPart.fPivotX - mMold.x() - mMold.texture().getWidth() / 2.0) * k;
        double fPivotY = (mPart.fPivotY - mMold.y()) * k;
        Raw mRaw = new Raw(t, fPivotX, fPivotY,
                mPart.fScaleX * Math.pow(c.build(), mPart.fBuildPower) / k, mPart.fScaleY / k);
        if (mPart == Part.FOREARM) {
            double fSlim = Math.min(1, t.getWidth() / (k * mMold.texture().getWidth()));
            mRaw = withFist(mRaw, k, fSlim, c.skin());
        }
        this.put(mPart, Layer.FULL, mRaw);
        if (mPart == Part.TORSO) return;
        this.put(mPart, Layer.CORE, peel(mRaw, Double.POSITIVE_INFINITY));
        if (mPart == Part.UPPER_ARM) {
            double fOpen = mRaw.pivotY() + SHOULDER_OPEN * k;
            this.mSprites.put(new Key(mPart, Layer.OPEN, false), levels(peel(mRaw, fOpen), false));
        }
    }

    private void put(Part mPart, Layer mLayer, Raw r) {
        Sprite[] mNear = levels(r, false);
        this.mSprites.put(new Key(mPart, mLayer, false), mNear);
        // Il busto non sta mai dietro: niente copia scurita.
        this.mSprites.put(new Key(mPart, mLayer, true), mPart == Part.TORSO ? mNear : levels(r, true));
    }

    private static Raw peel(Raw r, double fBottom) {
        return new Raw(PartSheet.peel(r.texture(), OUTLINE_WIDTH, fBottom), r.pivotX(), r.pivotY(), r.scaleX(), r.scaleY());
    }

    private static PartSheet.Piece mold(Texture mSheet, Part mPart) {
        PartSheet.Piece mPiece = PartSheet.piece(mSheet, 3, 2, mPart.nCol, mPart.nRow);
        if (mPiece == null) throw new IllegalStateException("Manichino senza il pezzo " + mPart);
        return mPiece;
    }

    /** Aggiunge il pugno, rimpicciolito di fSlim per gli avambracci piu' sottili di quello del manichino. */
    private static Raw withFist(Raw r, double k, double fSlim, int iSkin) {
        int nSide = (int) Math.ceil(70 * k);
        int nBottom = (int) Math.ceil(70 * k);
        Texture t = PartSheet.copy(r.texture(), 0, 0, r.texture().getWidth(), r.texture().getHeight(), nSide, nBottom);
        double cx = r.pivotX() + nSide + FIST_X * k;
        double cy = r.pivotY() + FIST_Y * k;
        int[] iColors = {OUTLINE, PartSheet.shade(iSkin, 0.86, 255), iSkin};
        for (int i = 0; i < FIST.length; i++) {
            double[] f = FIST[i];
            double q = k * fSlim;
            // Il contorno va sotto l'avambraccio: cosi' circonda la mano senza tagliare il polso.
            PartSheet.ellipse(t, cx + f[0] * q, cy + f[1] * q, f[2] * q, f[3] * q, iColors[i], i == 0);
        }
        return new Raw(t, r.pivotX() + nSide, r.pivotY(), r.scaleX(), r.scaleY());
    }

    private void addHeads(Texture mSheet, Texture mMoldSheet, CharacterSheet c) {
        PartSheet.Piece mMold = mold(mMoldSheet, Part.HEAD);
        boolean bSix = mSheet != null && hasSixFaces(mSheet);
        int nCols = bSix ? 3 : 2;
        int nRows = bSix ? 2 : 1;
        Texture mNormal = (mSheet == null) ? null : PartSheet.cut(mSheet, nCols, nRows, 0, 0);
        Sprite[] mDefault;
        double k = 1;
        if (mNormal == null) {
            mDefault = levels(new Raw(PartSheet.tint(mMold.texture(), c.skin()),
                    Part.HEAD.fPivotX - mMold.x(), Part.HEAD.fPivotY - mMold.y(), 1, 1), false);
        } else {
            k = mNormal.getHeight() / (mMold.texture().getHeight() * HEAD_SCALE);
            mDefault = levels(head(mNormal, mMold, k), false);
        }
        for (Face mFace : Face.values()) {
            int i = mFace.ordinal();
            Texture t = (mNormal == null || i == 0 || i >= nCols * nRows) ? null
                    : PartSheet.cut(mSheet, nCols, nRows, i % nCols, i / nCols);
            this.mFaces.put(mFace, (t == null) ? mDefault : levels(head(t, mMold, k), false));
        }
        this.mSprites.put(new Key(Part.HEAD, Layer.FULL, false), mDefault);
        this.mSprites.put(new Key(Part.HEAD, Layer.FULL, true), mDefault);
    }

    /** Testa di un foglio, agganciata dal centro e dal fondo del collo: barba e capelli non la spostano. */
    private static Raw head(Texture t, PartSheet.Piece mMold, double k) {
        Texture m = mMold.texture();
        double fPivotX = neckCenter(t) + (Part.HEAD.fPivotX - mMold.x() - neckCenter(m)) * k;
        double fPivotY = t.getHeight() - (mMold.y() + m.getHeight() - Part.HEAD.fPivotY) * k;
        return new Raw(t, fPivotX, fPivotY, 1 / k, 1 / k);
    }

    /** Media delle colonne piene vicino al fondo, escluso il bordo arrotondato. */
    private static double neckCenter(Texture t) {
        int h = t.getHeight();
        double fSum = 0;
        int n = 0;
        for (int y = h - 1 - h * 40 / 735; y < h - 1 - h * 10 / 735; y++) {
            for (int x = 0; x < t.getWidth(); x++) {
                if (t.getPixel(x, y) >>> 24 <= 128) continue;
                fSum += x + 0.5;
                n++;
            }
        }
        return (n == 0) ? t.getWidth() / 2.0 : fSum / n;
    }

    private static Sprite[] levels(Raw r, boolean bFar) {
        Sprite[] mSprites = new Sprite[LEVELS.length];
        for (int i = 0; i < LEVELS.length; i++) {
            double fPerUnit = LEVELS[i] / FIGURE_HEIGHT;
            double fX = r.scaleX() * fPerUnit;
            double fY = r.scaleY() * fPerUnit;
            Texture t = PartSheet.reduce(r.texture(), fX, fY);
            mSprites[i] = new Sprite(bFar ? PartSheet.darken(t) : t, 1 + r.pivotX() * fX, 1 + r.pivotY() * fY, 1 / fPerUnit);
        }
        return mSprites;
    }
}
