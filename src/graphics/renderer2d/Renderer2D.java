package graphics.renderer2d;

import core.log.Log;
import core.log.LogCategory;
import graphics.Texture;
import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.BlendMode;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;

import java.util.IdentityHashMap;

/**************************************************************************
 * Renderer 2D immediate-mode. Disegna su un GraphicsContext di JavaFX —
 * nessun pixel buffer allocato internamente.
 */
public class Renderer2D {

    protected final GraphicsContext mGC;

    protected Color mFillColor = Color.WHITE;
    protected Color mStrokeColor = Color.WHITE;
    protected double mStrokeWidth = 1.0;
    protected Font mFont = Font.getDefault();
    protected int nSaveDepth = 0;

    protected final IdentityHashMap<Texture, WritableImage> mTextureCache = new IdentityHashMap<>();


    // Viewport FIT: mappa la risoluzione virtuale sul canvas reale.
    protected final Viewport mViewport;
    protected boolean bFrameOpen = false;


    /** Riceve il GC da GameCanvas.getGraphicsContext() e il Viewport della finestra. */
    public Renderer2D(GraphicsContext gc, Viewport viewport) {
        this.mGC = gc;
        this.mViewport = viewport;
    }

    /** Viewport usato per la trasformazione virtuale -> finestra. */
    public Viewport getViewport() {
        return this.mViewport;
    }

    // ---------------------------------------------------------------
    // Lifecycle
    // ---------------------------------------------------------------

    /**
     * Inizia il frame: bande nere sull'intero canvas, poi trasformazione
     * virtuale -> finestra (scala FIT + offset), clip all'area di gioco e
     * sfondo argb sull'area virtuale. Da qui in poi si disegna in coordinate virtuali.
     */
    public void begin(int argbBackground) {
        this.recoverFromAbortedFrame();
        double w = this.mGC.getCanvas().getWidth();
        double h = this.mGC.getCanvas().getHeight();
        this.mGC.setTransform(1, 0, 0, 1, 0, 0);
        this.mGC.clearRect(0, 0, w, h);
        this.mGC.setFill(Color.BLACK);
        this.mGC.fillRect(0, 0, w, h);

        double vw = this.mViewport.getVirtualWidth();
        double vh = this.mViewport.getVirtualHeight();
        this.mGC.save();
        this.mGC.translate(this.mViewport.getOffsetX(), this.mViewport.getOffsetY());
        this.mGC.scale(this.mViewport.getScale(), this.mViewport.getScale());
        this.mGC.beginPath();
        this.mGC.rect(0, 0, vw, vh);
        this.mGC.closePath();
        this.mGC.clip();
        this.mGC.setFill(colorFromARGB(argbBackground));
        this.mGC.fillRect(0, 0, vw, vh);
        this.mGC.setFill(this.mFillColor);
        this.bFrameOpen = true;
    }

    /** Se il frame precedente e' stato interrotto (eccezione prima di end() o push/pop
     * sbilanciati) ripristina lo stack del GraphicsContext e lo segnala nel log. */
    private void recoverFromAbortedFrame() {
        if (!this.bFrameOpen && this.nSaveDepth == 0) return;
        Log.error(LogCategory.RENDER, "Frame precedente non chiuso (frameOpen=" + this.bFrameOpen
                + ", saveDepth=" + this.nSaveDepth + "): ripristino lo stato del renderer");
        int nRestores = this.nSaveDepth + (this.bFrameOpen ? 1 : 0);
        for (int i = 0; i < nRestores; i++) {
            this.mGC.restore();
        }
        this.nSaveDepth = 0;
        this.bFrameOpen = false;
    }

    /** Termina il frame: rimuove trasformazione virtuale e clip, rifinisce le bande nere. Se push/pop sono
     * sbilanciati (es. eccezione a meta' frame) ripristina lo stack invece di lanciare,
     * cosi' da non mascherare l'eccezione originale quando e' chiamato in un finally. */
    public void end() {
        if (this.nSaveDepth != 0) {
            Log.error(LogCategory.RENDER, "end() con push/pop sbilanciati (saveDepth=" + this.nSaveDepth + "): ripristino");
            for (int i = 0; i < this.nSaveDepth; i++) {
                this.mGC.restore();
            }
            this.nSaveDepth = 0;
        }
        if (this.bFrameOpen) {
            this.mGC.restore();
            this.bFrameOpen = false;
            this.coverPartialEdges();
        }
    }

    /**
     * Ridisegna le bande nere fino al primo pixel intero dell'area di gioco. Sui pixel di bordo coperti
     * solo in parte il clip sfuma anche il buio della luce ambiente: resterebbe una riga chiara.
     */
    private void coverPartialEdges() {
        double w = this.mGC.getCanvas().getWidth(), h = this.mGC.getCanvas().getHeight();
        int x0 = this.mViewport.innerLeft(), x1 = this.mViewport.innerRight();
        int y0 = this.mViewport.innerTop(), y1 = this.mViewport.innerBottom();
        this.mGC.setFill(Color.BLACK);
        if (x0 > 0) this.mGC.fillRect(0, 0, x0, h);
        if (x1 < w) this.mGC.fillRect(x1, 0, w - x1, h);
        if (y0 > 0) this.mGC.fillRect(0, 0, w, y0);
        if (y1 < h) this.mGC.fillRect(0, y1, w, h - y1);
    }

    /** True se nessun frame e' aperto e lo stack di trasformazioni e' bilanciato. */
    public boolean isClean() {
        return !this.bFrameOpen && this.nSaveDepth == 0;
    }

    // ---------------------------------------------------------------
    // Transform stack
    // ---------------------------------------------------------------

    public void pushTransform() {
        this.mGC.save();
        this.nSaveDepth++;
    }

    public void popTransform() {
        this.mGC.restore();
        this.nSaveDepth--;
    }

    /** Salva lo stato e applica la trasformazione della camera. */
    public void pushCamera(Camera2D camera) {
        this.mGC.save();
        camera.applyTransform(this.mGC, this.mViewport.getVirtualWidth(), this.mViewport.getVirtualHeight());
        this.nSaveDepth++;
    }

    /** Alias semantico di popTransform(). */
    public void popCamera() {
        this.popTransform();
    }

    public void translate(double dx, double dy) {
        this.mGC.translate(dx, dy);
    }

    public void scale(double sx, double sy) {
        this.mGC.scale(sx, sy);
    }

    public void rotate(double angleRadians) {
        this.mGC.rotate(Math.toDegrees(angleRadians));
    }

    // ---------------------------------------------------------------
    // Stato colore e stile
    // ---------------------------------------------------------------

    public void setFillColor(int argb) {
        this.mFillColor = colorFromARGB(argb);
        this.mGC.setFill(this.mFillColor);
    }

    /**
     * Riempimento con gradiente verticale da y0 a y1 (coordinate correnti, non proporzionale).
     * @param fStops posizioni 0..1 crescenti; @param mArgb colori corrispondenti.
     * Il prossimo setFillColor torna al colore pieno.
     */
    public void setFillVerticalGradient(double y0, double y1, double[] fStops, int[] mArgb) {
        Stop[] mGradientStops = new Stop[Math.min(fStops.length, mArgb.length)];
        for (int i = 0; i < mGradientStops.length; i++) {
            mGradientStops[i] = new Stop(fStops[i], colorFromARGB(mArgb[i]));
        }
        this.mGC.setFill(new LinearGradient(0, y0, 0, y1, false, CycleMethod.NO_CYCLE, mGradientStops));
    }

    public void setStrokeColor(int argb) {
        this.mStrokeColor = colorFromARGB(argb);
        this.mGC.setStroke(this.mStrokeColor);
    }

    public void setStrokeWidth(double w) {
        this.mStrokeWidth = w;
        this.mGC.setLineWidth(w);
    }

    public void setAlpha(double alpha) {
        this.mGC.setGlobalAlpha(alpha);
    }

    /** Filtro sulle immagini ingrandite o ruotate: spento per i pixel netti del terreno, acceso per sfondo e particelle. */
    public void setImageSmoothing(boolean bSmooth) {
        this.mGC.setImageSmoothing(bSmooth);
    }

    public void setBlendMode(BlendMode mode) {
        this.mGC.setGlobalBlendMode(mode);
    }

    private static Color colorFromARGB(int argb) {
        double a = ((argb >> 24) & 0xFF) / 255.0;
        double r = ((argb >> 16) & 0xFF) / 255.0;
        double g = ((argb >> 8) & 0xFF) / 255.0;
        double b = (argb & 0xFF) / 255.0;
        return new Color(r, g, b, a);
    }

    // ---------------------------------------------------------------
    // Primitive geometriche
    // ---------------------------------------------------------------

    public void fillRect(double x, double y, double w, double h) {
        this.mGC.fillRect(x, y, w, h);
    }

    public void strokeRect(double x, double y, double w, double h) {
        this.mGC.strokeRect(x, y, w, h);
    }

    public void fillRoundRect(double x, double y, double w, double h, double arcW, double arcH) {
        this.mGC.fillRoundRect(x, y, w, h, arcW, arcH);
    }

    public void strokeRoundRect(double x, double y, double w, double h, double arcW, double arcH) {
        this.mGC.strokeRoundRect(x, y, w, h, arcW, arcH);
    }

    public void fillCircle(double cx, double cy, double r) {
        this.mGC.fillOval(cx - r, cy - r, r * 2, r * 2);
    }

    public void strokeCircle(double cx, double cy, double r) {
        this.mGC.strokeOval(cx - r, cy - r, r * 2, r * 2);
    }

    public void fillOval(double x, double y, double w, double h) {
        this.mGC.fillOval(x, y, w, h);
    }

    public void strokeOval(double x, double y, double w, double h) {
        this.mGC.strokeOval(x, y, w, h);
    }

    public void drawLine(double x1, double y1, double x2, double y2) {
        this.mGC.strokeLine(x1, y1, x2, y2);
    }

    public void drawPolyline(double[] xs, double[] ys) {
        this.mGC.strokePolyline(xs, ys, Math.min(xs.length, ys.length));
    }

    public void fillPolygon(double[] xs, double[] ys) {
        this.mGC.fillPolygon(xs, ys, Math.min(xs.length, ys.length));
    }

    public void strokePolygon(double[] xs, double[] ys) {
        this.mGC.strokePolygon(xs, ys, Math.min(xs.length, ys.length));
    }

    // ---------------------------------------------------------------
    // Testo
    // ---------------------------------------------------------------

    public void setFont(String family, double size) {
        this.setFont(new Font(family, size));
    }

    public void setFont(Font font) {
        this.mFont = font;
        this.mGC.setFont(font);
    }

    public void setTextAlign(TextAlignment align) {
        this.mGC.setTextAlign(align);
    }

    public void setTextBaseline(VPos baseline) {
        this.mGC.setTextBaseline(baseline);
    }

    public void drawText(String text, double x, double y) {
        this.mGC.fillText(text, x, y);
    }

    /** Disegna testo centrato su (cx, cy), misurando i bounds col Font corrente. */
    public void drawTextCentered(String text, double cx, double cy) {
        Text mText = new Text(text);
        mText.setFont(this.mGC.getFont());
        double w = mText.getLayoutBounds().getWidth();
        double h = mText.getLayoutBounds().getHeight();
        this.mGC.fillText(text, cx - w / 2.0, cy + h / 4.0);
    }

    // ---------------------------------------------------------------
    // Texture e sprite
    // ---------------------------------------------------------------

    public void drawTexture(Texture tex, double x, double y) {
        WritableImage img = this.getOrCreateImage(tex);
        this.mGC.drawImage(img, x, y);
    }

    public void drawTexture(Texture tex, double x, double y, double w, double h) {
        WritableImage img = this.getOrCreateImage(tex);
        this.mGC.drawImage(img, x, y, w, h);
    }

    public void drawTextureRegion(
            Texture tex,
            double srcX, double srcY, double srcW, double srcH,
            double dstX, double dstY, double dstW, double dstH
    ) {
        WritableImage img = this.getOrCreateImage(tex);
        this.mGC.drawImage(img, srcX, srcY, srcW, srcH, dstX, dstY, dstW, dstH);
    }

    private WritableImage getOrCreateImage(Texture tex) {
        WritableImage img = this.mTextureCache.get(tex);
        if (img == null) {
            img = new WritableImage(tex.getWidth(), tex.getHeight());
            img.getPixelWriter().setPixels(
                    0, 0, tex.getWidth(), tex.getHeight(),
                    PixelFormat.getIntArgbPreInstance(), tex.getPixels(),
                    0, tex.getWidth()
            );
            this.mTextureCache.put(tex, img);
        }
        return img;
    }

    /**
     * Ricopia nell'immagine in cache solo il rettangolo indicato della texture (clippato).
     * Se la texture non e' ancora in cache non fa nulla: verra' creata intera al prossimo draw.
     */
    public void updateTextureRegion(Texture tex, int x, int y, int w, int h) {
        WritableImage img = this.mTextureCache.get(tex);
        if (img == null) return;
        int nX0 = Math.max(0, x), nY0 = Math.max(0, y);
        int nX1 = Math.min(tex.getWidth(), x + w), nY1 = Math.min(tex.getHeight(), y + h);
        if (nX1 <= nX0 || nY1 <= nY0) return;
        img.getPixelWriter().setPixels(
                nX0, nY0, nX1 - nX0, nY1 - nY0,
                PixelFormat.getIntArgbPreInstance(), tex.getPixels(),
                nY0 * tex.getWidth() + nX0, tex.getWidth());
    }

    /** Immagine in cache per una texture (null se non ancora disegnata). */
    public WritableImage getCachedImage(Texture tex) {
        return this.mTextureCache.get(tex);
    }

    /** Rimuove una texture dalla cache, forzando la rigenerazione al prossimo draw. */
    public void invalidateTexture(Texture tex) {
        this.mTextureCache.remove(tex);
    }

    /** Svuota tutta la cache texture. */
    public void clearTextureCache() {
        this.mTextureCache.clear();
    }
}
