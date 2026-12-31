package graphics.ui;

import graphics.renderer2d.Renderer2D;
import javafx.geometry.VPos;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** Disegni di base di HUD e menu, in coordinate virtuali. */
public final class UiDraw {

    private static final String SYMBOL = "∞", ELLIPSIS = "…";
    /** Tutti i segmenti dell'orologio, che si intravedono spenti sotto l'ora. */
    private static final String ALL_SEGMENTS = "88:88";
    private static final int SEGMENTS_OFF = 0x20000000 | UiStyle.LCD_ON & 0xFFFFFF;

    /** Baloo 2 disegna ∞ piu' piccolo delle lettere di Lilita One. */
    private static final double SYMBOL_SCALE = 1.35;

    /** Freccia: lunghezza, base e oscillazione (px); pulsazione (rad/s). */
    public static final double ARROW_LENGTH = 22, ARROW_BASE = 26, ARROW_SWAY = 4;
    private static final double ARROW_SPEED = 5, ARROW_OUTLINE = 3;

    /** Parte di un testo; symbol = da scrivere col font dei simboli. */
    public record Run(String text, boolean symbol) {}


    private UiDraw() {
    }

    /** Passa alle coordinate 1280x720 dell'interfaccia, in alto a sinistra; si chiude con popTransform. @return px virtuali per unita' */
    public static double push(Renderer2D g) {
        double k = g.getViewport().getVirtualWidth() / UiStyle.WIDTH;
        g.pushTransform();
        g.scale(k, k);
        return k;
    }

    /** Pannello arrotondato con bordo spesso fBorder. */
    public static void panel(Renderer2D g, double x, double y, double w, double h, int iBorder, double fBorder) {
        g.setFillColor(UiStyle.PANEL);
        g.fillRoundRect(x, y, w, h, UiStyle.ARC, UiStyle.ARC);
        border(g, x, y, w, h, iBorder, fBorder);
    }

    public static void border(Renderer2D g, double x, double y, double w, double h, int iColor, double fWidth) {
        g.setStrokeColor(iColor);
        g.setStrokeWidth(fWidth);
        g.strokeRoundRect(x, y, w, h, UiStyle.ARC, UiStyle.ARC);
    }

    /**
     * Barra arrotondata.
     * @param fPart parte piena, da 0 a 1
     * @param bFromRight si riempie da destra
     */
    public static void bar(Renderer2D g, double x, double y, double w, double h, double fPart, int iColor, boolean bFromRight) {
        g.setFillColor(UiStyle.BAR_EMPTY);
        g.fillRoundRect(x, y, w, h, h, h);
        if (fPart <= 0) return;
        double fFull = Math.max(h, w * Math.min(1, fPart));
        g.setFillColor(iColor);
        g.fillRoundRect(bFromRight ? x + w - fFull : x, y, fFull, h, h, h);
    }

    /** Testo su una riga, simboli compresi. @param y centro della riga */
    public static void text(Renderer2D g, String mText, double x, double y, double fSize, int iColor, TextAlignment mAlign) {
        List<Run> l = runs(mText);
        g.setFillColor(iColor);
        g.setTextBaseline(VPos.CENTER);
        if (l.size() == 1) {
            g.setFont(font(l.getFirst(), fSize));
            g.setTextAlign(mAlign);
            g.drawText(mText, x, y);
        } else {
            double fWidth = l.stream().mapToDouble(r -> width(r.text(), font(r, fSize))).sum();
            double fX = mAlign == TextAlignment.CENTER ? x - fWidth / 2 : mAlign == TextAlignment.RIGHT ? x - fWidth : x;
            g.setTextAlign(TextAlignment.LEFT);
            for (Run r : l) {
                g.setFont(font(r, fSize));
                g.drawText(r.text(), fX, y);
                fX += width(r.text(), font(r, fSize));
            }
        }
        g.setTextAlign(TextAlignment.LEFT);
        g.setTextBaseline(VPos.BASELINE);
    }

    /** Testo centrato in (x, y) con un bordo sottile, leggibile su fondi chiari e scuri. */
    public static void outlined(Renderer2D g, String mText, double x, double y, double fSize, int iColor, int iOutline) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                if (dx != 0 || dy != 0) text(g, mText, x + dx, y + dy, fSize, iOutline, TextAlignment.CENTER);
            }
        }
        text(g, mText, x, y, fSize, iColor, TextAlignment.CENTER);
    }

    /**
     * Freccia a triangolo che oscilla avanti e indietro, col contorno chiaro che la stacca da cielo e terreno.
     * @param x punta nel punto piu' avanzato, con y
     * @param dx verso in cui indica (unitario, lungo un asse), con dy
     * @param fTime tempo trascorso (s)
     */
    public static void arrow(Renderer2D g, double x, double y, double dx, double dy, double fTime, int iColor) {
        double fSway = ARROW_SWAY * (0.5 + 0.5 * Math.sin(ARROW_SPEED * fTime)), fTipX = x - dx * fSway, fTipY = y - dy * fSway;
        double fBackX = fTipX - dx * ARROW_LENGTH, fBackY = fTipY - dy * ARROW_LENGTH, h = ARROW_BASE / 2;
        double[] xs = {fTipX, fBackX - dy * h, fBackX + dy * h}, ys = {fTipY, fBackY + dx * h, fBackY - dx * h};
        g.setStrokeColor(UiStyle.TEXT);
        g.setStrokeWidth(ARROW_OUTLINE);
        g.strokePolygon(xs, ys);
        g.setFillColor(iColor);
        g.fillPolygon(xs, ys);
    }

    /** Ora a sette segmenti centrata in (x, y), sopra i segmenti spenti. */
    public static void clock(Renderer2D g, String mText, double x, double y, double fSize, int iColor) {
        g.setFont(UiStyle.clock(fSize));
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.setFillColor(SEGMENTS_OFF);
        g.drawText(ALL_SEGMENTS, x, y);
        g.setFillColor(iColor);
        g.drawText(mText, x, y);
        g.setTextAlign(TextAlignment.LEFT);
        g.setTextBaseline(VPos.BASELINE);
    }

    /** Spezza il testo attorno a ∞. */
    public static List<Run> runs(String mText) {
        List<Run> l = new ArrayList<>();
        int nFrom = 0;
        for (int i; (i = mText.indexOf(SYMBOL, nFrom)) >= 0; nFrom = i + SYMBOL.length()) {
            if (i > nFrom) l.add(new Run(mText.substring(nFrom, i), false));
            l.add(new Run(SYMBOL, true));
        }
        if (nFrom < mText.length()) l.add(new Run(mText.substring(nFrom), false));
        return l;
    }

    /** Il testo se sta in fWidth, altrimenti accorciato con "…"; vuoto se non sta nemmeno quello. */
    public static String fit(String mText, double fWidth, ToDoubleFunction<String> mMeasure) {
        if (mMeasure.applyAsDouble(mText) <= fWidth) return mText;
        for (int n = mText.length() - 1; n >= 0; n--) {
            String s = mText.substring(0, n) + ELLIPSIS;
            if (mMeasure.applyAsDouble(s) <= fWidth) return s;
        }
        return "";
    }

    /** Larghezza di un testo (px). */
    public static double width(String mText, Font mFont) {
        Text t = new Text(mText);
        t.setFont(mFont);
        return t.getLayoutBounds().getWidth();
    }

    private static Font font(Run r, double fSize) {
        return r.symbol() ? UiStyle.symbol(fSize * SYMBOL_SCALE) : UiStyle.text(fSize);
    }
}
