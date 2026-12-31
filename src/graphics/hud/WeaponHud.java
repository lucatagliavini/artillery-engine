package graphics.hud;

import game.weapon.WeaponDef;
import game.weapon.WeaponParams;
import graphics.hud.MatchHud.Box;
import graphics.puppet.PuppetParts;
import graphics.puppet.PuppetParts.Sprite;
import graphics.renderer2d.Renderer2D;
import graphics.ui.UiDraw;
import graphics.ui.UiStyle;
import graphics.weapon.WeaponSprites;
import javafx.scene.text.TextAlignment;

/** Arma in mano, colpi rimasti e carica, in basso al centro (coordinate virtuali). */
public final class WeaponHud {

    private static final double WIDTH = 420, HEIGHT = 44, BORDER = 2, ICON_WIDTH = 64, ICON_HEIGHT = 32, BAR_HEIGHT = 7, TEXT_SIZE = 17;
    private static final int BAR_LOW = 0xFFF3C83C, BAR_HIGH = 0xFFE4572E;
    /** Carica oltre cui la barra cambia colore. */
    private static final double HIGH_CHARGE = 0.7;


    private WeaponHud() {
    }

    /** "Nome · colpi"; -1 = infiniti. */
    public static String text(WeaponDef d, int nAmmo) {
        return d.name() + " · " + (nAmmo < 0 ? "∞" : String.valueOf(nAmmo));
    }

    /** Posizione del pannello, a 1280x720. */
    public static Box box() {
        return new Box((UiStyle.WIDTH - WIDTH) / 2, UiStyle.HEIGHT - UiStyle.MARGIN - HEIGHT, WIDTH, HEIGHT);
    }

    /** @param fCharge carica in corso, da 0 a 1 */
    public static void draw(Renderer2D g, WeaponDef d, WeaponSprites s, int nAmmo, double fCharge) {
        double k = UiDraw.push(g);
        // Resta attaccato al bordo in basso anche se lo schermo non e' 16:9.
        g.translate(0, g.getViewport().getVirtualHeight() / k - UiStyle.HEIGHT);
        Box b = box();
        UiDraw.panel(g, b.x(), b.y(), b.w(), b.h(), UiStyle.BORDER, BORDER);
        Sprite i = s.arma(PuppetParts.LEVELS.length - 1);
        double w = i.texture().getWidth(), h = i.texture().getHeight(), f = Math.min(ICON_WIDTH / w, ICON_HEIGHT / h);
        g.drawTexture(i.texture(), b.x() + 10 + (ICON_WIDTH - w * f) / 2, b.y() + (HEIGHT - h * f) / 2, w * f, h * f);

        boolean bBar = d.params() instanceof WeaponParams.Thrown;
        double fTextX = b.x() + ICON_WIDTH + 22;
        UiDraw.text(g, text(d, nAmmo), fTextX, b.y() + HEIGHT / 2 - (bBar ? 6 : 0), TEXT_SIZE, UiStyle.TEXT, TextAlignment.LEFT);
        if (bBar) {
            UiDraw.bar(g, fTextX, b.y() + HEIGHT - BAR_HEIGHT - 8, WIDTH - ICON_WIDTH - 36, BAR_HEIGHT, fCharge,
                    fCharge < HIGH_CHARGE ? BAR_LOW : BAR_HIGH, false);
        }
        g.popTransform();
    }
}
