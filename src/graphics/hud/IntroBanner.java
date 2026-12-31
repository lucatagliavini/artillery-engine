package graphics.hud;

import core.config.TeamSettings;
import graphics.renderer2d.Renderer2D;
import graphics.ui.UiDraw;
import graphics.ui.UiStyle;
import javafx.scene.text.TextAlignment;

/** Durante la presentazione: quale squadra comincia. */
public final class IntroBanner {

    private static final double WIDTH = 520, HEIGHT = 64, Y = 560, SIZE = 34, BORDER = 3, HINT_GAP = 22, HINT_SIZE = 18;
    private static final String HINT = "Spazio per saltare";


    private IntroBanner() {
    }

    public static void draw(Renderer2D g, TeamSettings mTeam) {
        double x = (UiStyle.WIDTH - WIDTH) / 2, fCenter = UiStyle.WIDTH / 2;
        UiDraw.push(g);
        g.setFillColor(mTeam.color());
        g.fillRoundRect(x, Y, WIDTH, HEIGHT, UiStyle.ARC, UiStyle.ARC);
        UiDraw.border(g, x, Y, WIDTH, HEIGHT, UiStyle.BORDER, BORDER);
        String mText = UiDraw.fit("Cominciano i " + mTeam.name(), WIDTH - 2 * UiStyle.MARGIN, s -> UiDraw.width(s, UiStyle.text(SIZE)));
        UiDraw.text(g, mText, fCenter, Y + HEIGHT / 2, SIZE, UiStyle.TEXT, TextAlignment.CENTER);
        UiDraw.text(g, HINT, fCenter, Y + HEIGHT + HINT_GAP, HINT_SIZE, UiStyle.TEXT, TextAlignment.CENTER);
        g.popTransform();
    }
}
