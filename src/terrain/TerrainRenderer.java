package terrain;

import core.config.MapSettings;
import core.log.Log;
import core.log.LogCategory;
import graphics.Texture;
import graphics.renderer2d.Renderer2D;

/**********************************************************************************************
 * Disegno del terreno: una texture ARGB grande quanto la mappa, calcolata dalla maschera.
 * Dopo un cratere vengono ricalcolati e ricaricati solo i pixel della regione sporca
 * (allargata dello spessore dell'erba, che dipende dalle celle sopra).
 * L'interno usa la tile del materiale ripetuta in coordinate mondo e scurita in profondita';
 * senza tile, la sfumatura colorDirt -> colorDirtDeep.
 * Colori opachi o trasparenti: gia' validi come ARGB premoltiplicato.
 */
public final class TerrainRenderer {

    private static final double MAX_SCORCH = 0.8;

    private final TerrainMask mMask;
    private final MapSettings mSettings;
    private final Texture mTile;
    private final int iTileEdge;
    private final Texture mTexture;
    /** Annerimento per cella: 0 = intatta, 255 = nera. */
    private final byte[] mScorch;


    public TerrainRenderer(TerrainMask mMask, MapSettings mSettings) {
        this(mMask, mSettings, null);
    }

    /** @param mTile tile ripetibile del materiale, null = colori di configurazione */
    public TerrainRenderer(TerrainMask mMask, MapSettings mSettings, Texture mTile) {
        this.mMask = mMask;
        this.mSettings = mSettings;
        this.mTile = mTile;
        this.iTileEdge = mTile == null ? 0 : TerrainTile.toneColor(mTile, mSettings.edgeTone());
        this.mTexture = new Texture(mMask.width(), mMask.height());
        this.mScorch = new byte[mMask.width() * mMask.height()];
        this.refresh(new IntRect(0, 0, mMask.width(), mMask.height()));
    }

    public Texture texture() {
        return this.mTexture;
    }

    /** Colore del pixel (x, y) secondo la cella e il suo intorno. */
    public int colorAt(int x, int y) {
        byte nCell = this.mMask.get(x, y);
        if (nCell == TerrainMask.EMPTY) return 0x00000000;
        if (nCell == TerrainMask.BEDROCK) return this.mSettings.colorBedrock();
        int c = this.dirtColorAt(x, y), nScorch = this.mScorch[y * this.mMask.width() + x] & 0xFF;
        return nScorch == 0 ? c : lerpColor(c, 0xFF000000, nScorch / 255.0);
    }

    /** Annerisce il terreno in una fascia di scorchWidth px attorno a un cratere: di piu' vicino al bordo. */
    public void scorch(double cx, double cy, double fRadius) {
        double fWidth = this.mSettings.scorchWidth(), fReach = fRadius + fWidth;
        if (!Double.isFinite(cx) || !Double.isFinite(cy) || !Double.isFinite(fRadius) || fRadius < 0 || fWidth <= 0) return;
        int nX = (int) Math.floor(cx - fReach), nY = (int) Math.floor(cy - fReach), nSize = (int) Math.ceil(2.0 * fReach) + 1;
        IntRect mBox = new IntRect(nX, nY, nSize, nSize).clip(this.mMask.width(), this.mMask.height());
        if (mBox == null) return;
        for (int y = mBox.y(); y < mBox.y() + mBox.h(); y++) {
            for (int x = mBox.x(); x < mBox.x() + mBox.w(); x++) {
                double d = Math.hypot(x + 0.5 - cx, y + 0.5 - cy);
                if (d <= fRadius || d > fReach || this.mMask.get(x, y) != TerrainMask.DIRT) continue;
                int i = y * this.mMask.width() + x, n = (int) Math.round(255 * MAX_SCORCH * (1.0 - (d - fRadius) / fWidth));
                if (n > (this.mScorch[i] & 0xFF)) this.mScorch[i] = (byte) n;
            }
        }
        this.mMask.markDirty(mBox);
    }

    private int dirtColorAt(int x, int y) {
        int g = this.mSettings.grassThickness();
        for (int k = 1; k <= g; k++) {
            if (y - k >= 0 && this.mMask.get(x, y - k) == TerrainMask.EMPTY) return this.edgeColorAt(y);
        }
        // Fianchi ripidi: bordo d'erba laterale di meta' spessore (minimo 1 px se l'erba e' attiva).
        int nSide = (g + 1) / 2;
        for (int k = 1; k <= nSide; k++) {
            if (this.isOpen(x - k, y) || this.isOpen(x + k, y)) return this.edgeColorAt(y);
        }
        if (this.mTile != null) {
            return this.darken(this.mTile.getPixel(x % this.mTile.getWidth(), y % this.mTile.getHeight()), y);
        }
        return shade(this.plainColor(y), (grain(x, y) % 17) - 8);
    }

    /**
     * Colore dello strato sui bordi esposti alla quota y: quello di configurazione se impostato,
     * altrimenti ricavato dalla tile (o, senza tile, dal colore della terra dimezzato).
     */
    public int edgeColorAt(int y) {
        if (this.mSettings.colorGrass().isPresent()) return this.mSettings.colorGrass().getAsInt();
        if (this.mTile != null) return this.darken(this.iTileEdge, y);
        return lerpColor(this.plainColor(y), 0xFF000000, 0.5);
    }

    /** Colore della polvere e dei detriti: tono medio del materiale. */
    public int dustColor() {
        return this.mTile != null ? TerrainTile.toneColor(this.mTile, 0.5) : this.mSettings.colorDirt();
    }

    private int plainColor(int y) {
        return lerpColor(this.mSettings.colorDirt(), this.mSettings.colorDirtDeep(), (double) y / this.mMask.height());
    }

    private int darken(int c, int y) {
        return lerpColor(c, 0xFF000000, (double) y / this.mMask.height() * this.mSettings.depthShade());
    }

    /** Cella vuota dentro la mappa (i bordi esterni non generano erba). */
    private boolean isOpen(int x, int y) {
        return x >= 0 && x < this.mMask.width() && this.mMask.get(x, y) == TerrainMask.EMPTY;
    }

    /** Applica le modifiche della maschera alla texture e all'immagine in cache. */
    public void sync(Renderer2D mRenderer) {
        IntRect mDirty = this.mMask.consumeDirtyRect();
        if (mDirty == null) return;
        int g = this.mSettings.grassThickness();
        IntRect mRegion = new IntRect(mDirty.x() - g, mDirty.y() - g, mDirty.w() + 2 * g, mDirty.h() + 2 * g)
                .clip(this.mMask.width(), this.mMask.height());
        if (mRegion == null) return;
        this.refresh(mRegion);
        mRenderer.updateTextureRegion(this.mTexture, mRegion.x(), mRegion.y(), mRegion.w(), mRegion.h());
        Log.debug(LogCategory.TERRAIN, "Terreno ridisegnato nella regione " + mRegion);
    }

    /** Disegna il terreno in coordinate mondo (la camera deve essere gia' applicata). */
    public void draw(Renderer2D mRenderer) {
        this.sync(mRenderer);
        mRenderer.drawTexture(this.mTexture, 0, 0);
    }

    // ---------------------------------------------------------------

    private void refresh(IntRect mRegion) {
        for (int y = mRegion.y(); y < mRegion.y() + mRegion.h(); y++) {
            for (int x = mRegion.x(); x < mRegion.x() + mRegion.w(); x++) {
                this.mTexture.setPixel(x, y, this.colorAt(x, y));
            }
        }
    }

    /** Hash intero deterministico di (x, y), non negativo: "grana" del terreno. */
    private static int grain(int x, int y) {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return (h ^ (h >>> 16)) & 0x7FFFFFFF;
    }

    private static int lerpColor(int a, int b, double t) {
        t = Math.max(0.0, Math.min(1.0, t));
        int r = (int) Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = (int) Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = (int) Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private static int shade(int c, int d) {
        int r = Math.max(0, Math.min(255, ((c >> 16) & 0xFF) + d));
        int g = Math.max(0, Math.min(255, ((c >> 8) & 0xFF) + d));
        int b = Math.max(0, Math.min(255, (c & 0xFF) + d));
        return (c & 0xFF000000) | (r << 16) | (g << 8) | b;
    }
}
