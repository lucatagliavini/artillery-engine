package graphics.hud;

import core.config.TeamSettings;
import graphics.hud.MatchHud.Box;
import graphics.renderer2d.Renderer2D;
import graphics.ui.UiDraw;
import graphics.ui.UiStyle;
import javafx.scene.text.TextAlignment;

import java.util.List;

/** Fine della partita: chi ha vinto e quanti danni ha fatto ogni squadra. */
public final class EndScreen {

    private static final double WIDTH = 520, HEIGHT = 230, BORDER = 4;
    private static final double TITLE_Y = 56, TITLE_SIZE = 40, BAND_HEIGHT = 60, ROWS_Y = 112, ROW_STEP = 30, ROW_SIZE = 20, ROW_INSET = 110;
    private static final double HINT_Y = 200, HINT_SIZE = 18;
    private static final String HINT = "Invio: nuova partita";


    private EndScreen() {
    }

    /** @param nWinner indice della squadra; -1 = pareggio */
    public static String title(List<TeamSettings> mTeams, int nWinner) {
        return nWinner < 0 ? "Pareggio" : "Vincono i " + mTeams.get(nWinner).name();
    }

    public static Box box() {
        return new Box((UiStyle.WIDTH - WIDTH) / 2, (UiStyle.HEIGHT - HEIGHT) / 2, WIDTH, HEIGHT);
    }

    /**
     * @param nWinner indice della squadra; -1 = pareggio
     * @param nDealt danni fatti da ogni squadra
     */
    public static void draw(Renderer2D g, List<TeamSettings> mTeams, int nWinner, int[] nDealt) {
        Box b = box();
        int iColor = nWinner < 0 ? UiStyle.TEXT : mTeams.get(nWinner).color();
        double fCenter = b.x() + b.w() / 2;
        UiDraw.push(g);
        UiDraw.panel(g, b.x(), b.y(), b.w(), b.h(), iColor, BORDER);
        // Fascia nel colore della squadra: scritto col suo colore, un nome scuro non si legge sul pannello.
        if (nWinner >= 0) {
            g.setFillColor(iColor);
            g.fillRoundRect(b.x() + UiStyle.MARGIN, b.y() + TITLE_Y - BAND_HEIGHT / 2, b.w() - 2 * UiStyle.MARGIN, BAND_HEIGHT, UiStyle.ARC, UiStyle.ARC);
        }
        String mTitle = UiDraw.fit(title(mTeams, nWinner), b.w() - 4 * UiStyle.MARGIN, s -> UiDraw.width(s, UiStyle.text(TITLE_SIZE)));
        UiDraw.text(g, mTitle, fCenter, b.y() + TITLE_Y, TITLE_SIZE, UiStyle.TEXT, TextAlignment.CENTER);
        for (int t = 0; t < mTeams.size(); t++) {
            double y = b.y() + ROWS_Y + t * ROW_STEP;
            UiDraw.text(g, "Danni dei " + mTeams.get(t).name(), b.x() + ROW_INSET, y, ROW_SIZE, UiStyle.TEXT, TextAlignment.LEFT);
            UiDraw.text(g, String.valueOf(nDealt[t]), b.x() + b.w() - ROW_INSET, y, ROW_SIZE, UiStyle.TEXT, TextAlignment.RIGHT);
        }
        UiDraw.text(g, HINT, fCenter, b.y() + HINT_Y, HINT_SIZE, UiStyle.WARNING, TextAlignment.CENTER);
        g.popTransform();
    }
}
