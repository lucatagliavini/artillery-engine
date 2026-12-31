package graphics.hud;

import game.weapon.WeaponDef;
import game.weapon.WeaponParams;
import graphics.puppet.PuppetParts;
import graphics.puppet.PuppetParts.Sprite;
import graphics.renderer2d.Renderer2D;
import graphics.weapon.WeaponSprites;
import javafx.geometry.VPos;
import javafx.scene.text.TextAlignment;

/** Arma in mano, colpi rimasti e carica, in basso al centro (coordinate virtuali). */
public final class WeaponHud {

    private static final double WIDTH = 420, HEIGHT = 44, MARGIN = 14, ARC = 14, ICON_WIDTH = 64, ICON_HEIGHT = 32, BAR_HEIGHT = 7;
    private static final int PANEL = 0xC01E2430, BORDER = 0xFF4A2008, TEXT = 0xFFFFF4DC, BAR_EMPTY = 0xFF3A4150;
    private static final int BAR_LOW = 0xFFF3C83C, BAR_HIGH = 0xFFE4572E;
    /** Carica oltre cui la barra cambia colore. */
    private static final double HIGH_CHARGE = 0.7;


    private WeaponHud() {
    }

    /** "Categoria · Nome · colpi"; -1 = infiniti. */
    public static String text(WeaponDef d, int nAmmo) {
        return d.category().label() + " · " + d.name() + " · " + (nAmmo < 0 ? "∞" : String.valueOf(nAmmo));
    }

    /** Posizione del pannello su uno schermo virtuale 1280x720. */
    public static MatchHud.Box box() {
        return new MatchHud.Box((1280 - WIDTH) / 2, 720 - MARGIN - HEIGHT, WIDTH, HEIGHT);
    }

    /** @param fCharge carica in corso, da 0 a 1 */
    public static void draw(Renderer2D g, WeaponDef d, WeaponSprites s, int nAmmo, double fCharge) {
        double x = (g.getViewport().getVirtualWidth() - WIDTH) / 2, y = g.getViewport().getVirtualHeight() - MARGIN - HEIGHT;
        g.setFillColor(PANEL);
        g.fillRoundRect(x, y, WIDTH, HEIGHT, ARC, ARC);
        g.setStrokeColor(BORDER);
        g.setStrokeWidth(2);
        g.strokeRoundRect(x, y, WIDTH, HEIGHT, ARC, ARC);
        Sprite i = s.arma(PuppetParts.LEVELS.length - 1);
        double w = i.texture().getWidth(), h = i.texture().getHeight(), k = Math.min(ICON_WIDTH / w, ICON_HEIGHT / h);
        g.drawTexture(i.texture(), x + 10 + (ICON_WIDTH - w * k) / 2, y + (HEIGHT - h * k) / 2, w * k, h * k);

        boolean bBar = d.params() instanceof WeaponParams.Thrown;
        double fTextX = x + ICON_WIDTH + 22, fBar = WIDTH - ICON_WIDTH - 36;
        g.setFillColor(TEXT);
        g.setFont("Segoe UI Semibold", 16);
        g.setTextAlign(TextAlignment.LEFT);
        g.setTextBaseline(VPos.CENTER);
        g.drawText(text(d, nAmmo), fTextX, y + HEIGHT / 2 - (bBar ? 6 : 0));
        g.setTextBaseline(VPos.BASELINE);
        if (!bBar) return;
        double fBarY = y + HEIGHT - BAR_HEIGHT - 8;
        g.setFillColor(BAR_EMPTY);
        g.fillRoundRect(fTextX, fBarY, fBar, BAR_HEIGHT, BAR_HEIGHT, BAR_HEIGHT);
        if (fCharge <= 0) return;
        g.setFillColor(fCharge < HIGH_CHARGE ? BAR_LOW : BAR_HIGH);
        g.fillRoundRect(fTextX, fBarY, Math.max(BAR_HEIGHT, fBar * fCharge), BAR_HEIGHT, BAR_HEIGHT, BAR_HEIGHT);
    }
}
