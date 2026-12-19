package graphics.hud;

import core.config.WeaponRules;
import game.weapon.WeaponDef;
import game.weapon.WeaponParams;
import graphics.puppet.PuppetParts;
import graphics.puppet.PuppetParts.Sprite;
import graphics.renderer2d.Renderer2D;
import graphics.weapon.WeaponSprites;
import javafx.geometry.VPos;
import javafx.scene.text.TextAlignment;

/** Arma in mano, colpi rimasti e carica, in basso al centro (coordinate virtuali); trucchi attivi in alto a destra. */
public final class WeaponHud {

    private static final double WIDTH = 420, HEIGHT = 44, MARGIN = 14, ARC = 14, ICON_WIDTH = 64, ICON_HEIGHT = 32, BAR_HEIGHT = 7;
    private static final int PANEL = 0xC01E2430, BORDER = 0xFF4A2008, TEXT = 0xFFFFF4DC, BAR_EMPTY = 0xFF3A4150, CHEATS = 0xFFFFC23C;
    private static final int BAR_LOW = 0xFFF3C83C, BAR_HIGH = 0xFFE4572E;
    /** Carica oltre cui la barra cambia colore. */
    private static final double HIGH_CHARGE = 0.7;
    private static final double CHEATS_WIDTH = 250, CHEATS_HEIGHT = 26;


    private WeaponHud() {
    }

    /** "Categoria · Nome · colpi"; -1 = infiniti. */
    public static String text(WeaponDef d, int nAmmo) {
        return d.category().label() + " · " + d.name() + " · " + (nAmmo < 0 ? "∞" : String.valueOf(nAmmo));
    }

    /** Trucchi attivi; vuota se nessuno. */
    public static String cheats(WeaponRules r) {
        if (!r.infiniteAmmo() && !r.infiniteTime()) return "";
        return "TRUCCHI: " + (r.infiniteAmmo() ? "munizioni ∞" : "") + (r.infiniteAmmo() && r.infiniteTime() ? ", " : "")
                + (r.infiniteTime() ? "tempo ∞" : "");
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

    public static void drawCheats(Renderer2D g, WeaponRules r) {
        String mText = cheats(r);
        if (mText.isEmpty()) return;
        double x = g.getViewport().getVirtualWidth() - MARGIN - CHEATS_WIDTH;
        g.setFillColor(PANEL);
        g.fillRoundRect(x, MARGIN, CHEATS_WIDTH, CHEATS_HEIGHT, ARC, ARC);
        g.setFillColor(CHEATS);
        g.setFont("Segoe UI Semibold", 14);
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.drawText(mText, x + CHEATS_WIDTH / 2, MARGIN + CHEATS_HEIGHT / 2);
        g.setTextAlign(TextAlignment.LEFT);
        g.setTextBaseline(VPos.BASELINE);
    }
}
