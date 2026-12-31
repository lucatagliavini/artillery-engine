package graphics.hud;

import animation.Face;
import core.config.TeamSettings;
import core.config.WeaponRules;
import game.team.Squads;
import game.team.Squads.Member;
import graphics.puppet.PuppetCast;
import graphics.puppet.PuppetParts;
import graphics.puppet.PuppetParts.Sprite;
import graphics.renderer2d.Renderer2D;
import graphics.ui.UiDraw;
import graphics.ui.UiStyle;
import javafx.scene.text.TextAlignment;

import java.util.ArrayList;
import java.util.List;

/**********************************************************************************************
 * Squadre e tempo del turno, sempre visibili (coordinate virtuali): una colonna per lato con testa, nome e vita di ognuno,
 * l'orologio in alto al centro e sotto i trucchi attivi.
 */
public final class MatchHud {

    /** Rettangolo in coordinate virtuali. */
    public record Box(double x, double y, double w, double h) {}

    /** Risoluzione virtuale a cui sono pensate le posizioni. */
    private static final double SCREEN_WIDTH = 1280;
    private static final double ROW_WIDTH = 220, ROW_HEIGHT = 40, ROW_STEP = 44;
    private static final double HEAD = 36, HEAD_INSET = 2, TEXT_INSET = 46, NAME_WIDTH = 164, NAME_Y = 14, NAME_SIZE = 16;
    private static final double BAR_LENGTH = 150, BAR_HEIGHT = 9, BAR_Y = 26;
    private static final int BAR = 0xFF7BC74D;
    private static final double BORDER = 2, ACTIVE_BORDER = 3, DEAD_ALPHA = 0.35;
    private static final double CLOCK_WIDTH = 128, CLOCK_HEIGHT = 48, CLOCK_SIZE = 32, LOW_TIME = 5;
    private static final double CHEATS_WIDTH = 250, CHEATS_HEIGHT = 26, CHEATS_GAP = 6, CHEATS_SIZE = 14;

    private final Squads mSquads;
    private final List<TeamSettings> mTeams;
    private final PuppetCast mCast;
    /** Vita mostrata dalle barre, per squadra e componente. */
    private final double[][] fShown;
    /** Nomi accorciati allo spazio, misurati al primo disegno. */
    private final String[][] mNames;


    /** @param mCast pezzi dei personaggi, per le teste; serve solo per disegnare */
    public MatchHud(Squads mSquads, List<TeamSettings> mTeams, PuppetCast mCast) {
        this.mSquads = mSquads;
        this.mTeams = mTeams;
        this.mCast = mCast;
        this.fShown = new double[mTeams.size()][];
        this.mNames = new String[mTeams.size()][];
        for (int t = 0; t < this.fShown.length; t++) {
            this.fShown[t] = mSquads.members(t).stream().mapToDouble(Member::max).toArray();
            this.mNames[t] = new String[this.fShown[t].length];
        }
    }

    /** Le barre scendono verso la vita vera, una vita massima al secondo. */
    public void step(double dt) {
        for (int t = 0; t < this.fShown.length; t++) {
            List<Member> l = this.mSquads.members(t);
            for (int i = 0; i < l.size(); i++) {
                Member m = l.get(i);
                this.fShown[t][i] = Math.max(m.hp(), this.fShown[t][i] - m.max() * dt);
            }
        }
    }

    /** Vita mostrata dalla barra. */
    public double shown(int nTeam, int i) {
        return this.fShown[nTeam][i];
    }

    /** Secondi arrotondati in su, mm:ss. */
    public static String clock(double fSeconds, boolean bInfinite) {
        if (bInfinite) return "--:--";
        // Il margine evita che 5.0000001, da somme di passi, diventi 6.
        int n = (int) Math.max(0, Math.ceil(fSeconds - 1e-6));
        return "%02d:%02d".formatted(n / 60, n % 60);
    }

    /** Il tempo sta per finire. */
    public static boolean low(double fSeconds) {
        return fSeconds <= LOW_TIME;
    }

    /** Trucchi attivi; vuota se nessuno. */
    public static String cheats(WeaponRules r) {
        if (!r.infiniteAmmo() && !r.infiniteTime()) return "";
        return "TRUCCHI: " + (r.infiniteAmmo() ? "munizioni ∞" : "") + (r.infiniteAmmo() && r.infiniteTime() ? ", " : "")
                + (r.infiniteTime() ? "tempo ∞" : "");
    }

    /** Lunghezza di una barra: in proporzione alla vita massima piu' alta in campo. */
    public static double barLength(int nMax, int nLargest) {
        return BAR_LENGTH * nMax / nLargest;
    }

    /** Riga i di una squadra: la prima a sinistra, la seconda a destra. */
    public static Box row(int nTeam, int i) {
        return new Box(nTeam == 0 ? UiStyle.MARGIN : SCREEN_WIDTH - UiStyle.MARGIN - ROW_WIDTH, UiStyle.MARGIN + i * ROW_STEP, ROW_WIDTH, ROW_HEIGHT);
    }

    public static Box clockBox() {
        return new Box((SCREEN_WIDTH - CLOCK_WIDTH) / 2, UiStyle.MARGIN, CLOCK_WIDTH, CLOCK_HEIGHT);
    }

    public static Box cheatsBox() {
        return new Box((SCREEN_WIDTH - CHEATS_WIDTH) / 2, UiStyle.MARGIN + CLOCK_HEIGHT + CHEATS_GAP, CHEATS_WIDTH, CHEATS_HEIGHT);
    }

    /** @param fSeconds secondi da mostrare sull'orologio */
    public void draw(Renderer2D g, double fSeconds, WeaponRules r) {
        g.pushTransform();
        // Le posizioni valgono per 1280 di larghezza: con un'altra risoluzione virtuale tutto si scala.
        double k = g.getViewport().getVirtualWidth() / SCREEN_WIDTH;
        g.scale(k, k);
        List<List<Member>> l = new ArrayList<>();
        for (int t = 0; t < this.mTeams.size(); t++) l.add(this.mSquads.members(t));
        int nLargest = l.stream().flatMap(List::stream).mapToInt(Member::max).max().orElse(1);
        for (int t = 0; t < l.size(); t++) {
            for (int i = 0; i < l.get(t).size(); i++) this.drawRow(g, t, i, l.get(t).get(i), nLargest);
        }
        drawClock(g, fSeconds, r.infiniteTime());
        drawCheats(g, cheats(r));
        g.popTransform();
    }

    private void drawRow(Renderer2D g, int nTeam, int i, Member m, int nLargest) {
        Box b = row(nTeam, i);
        boolean bRight = nTeam > 0;
        g.pushTransform();
        if (m.hp() <= 0) g.setAlpha(DEAD_ALPHA);
        UiDraw.panel(g, b.x(), b.y(), b.w(), b.h(), m.active() ? UiStyle.WARNING : this.mTeams.get(nTeam).color(), m.active() ? ACTIVE_BORDER : BORDER);
        this.drawHead(g, nTeam, m, bRight ? b.x() + b.w() - HEAD_INSET - HEAD / 2 : b.x() + HEAD_INSET + HEAD / 2, b.y() + b.h() / 2, bRight);
        double fTextX = bRight ? b.x() + b.w() - TEXT_INSET : b.x() + TEXT_INSET;
        if (this.mNames[nTeam][i] == null) {
            this.mNames[nTeam][i] = UiDraw.fit(m.sheet().name(), NAME_WIDTH, s -> UiDraw.width(s, UiStyle.text(NAME_SIZE)));
        }
        UiDraw.text(g, this.mNames[nTeam][i], fTextX, b.y() + NAME_Y, NAME_SIZE, UiStyle.TEXT, bRight ? TextAlignment.RIGHT : TextAlignment.LEFT);
        double fBar = barLength(m.max(), nLargest);
        UiDraw.bar(g, bRight ? fTextX - fBar : fTextX, b.y() + BAR_Y, fBar, BAR_HEIGHT, this.fShown[nTeam][i] / m.max(), BAR, bRight);
        g.popTransform();
    }

    /** Testa centrata in (cx, cy), specchiata per la squadra di destra: le due squadre si guardano. */
    private void drawHead(Renderer2D g, int nTeam, Member m, double cx, double cy, boolean bMirrored) {
        PuppetParts p = this.mCast.get(nTeam, m.sheet());
        // Il livello piu' piccolo che non va ingrandito sullo schermo.
        double fPixels = HEAD * g.getViewport().getScale() * g.getViewport().getVirtualWidth() / SCREEN_WIDTH;
        int n = 0;
        while (n < PuppetParts.LEVELS.length - 1 && p.head(Face.NORMAL, n).texture().getHeight() < fPixels) n++;
        Sprite s = p.head(Face.NORMAL, n);
        double w = s.texture().getWidth(), h = s.texture().getHeight(), k = Math.min(HEAD / w, HEAD / h);
        g.pushTransform();
        g.translate(cx, cy);
        g.scale(bMirrored ? -k : k, k);
        g.drawTexture(s.texture(), -w / 2, -h / 2);
        g.popTransform();
    }

    private static void drawClock(Renderer2D g, double fSeconds, boolean bInfinite) {
        Box b = clockBox();
        g.setFillColor(UiStyle.LCD_BACK);
        g.fillRoundRect(b.x(), b.y(), b.w(), b.h(), UiStyle.ARC, UiStyle.ARC);
        UiDraw.border(g, b.x(), b.y(), b.w(), b.h(), UiStyle.BORDER, ACTIVE_BORDER);
        UiDraw.clock(g, clock(fSeconds, bInfinite), b.x() + b.w() / 2, b.y() + b.h() / 2, CLOCK_SIZE,
                !bInfinite && low(fSeconds) ? UiStyle.LCD_LOW : UiStyle.LCD_ON);
    }

    private static void drawCheats(Renderer2D g, String mText) {
        if (mText.isEmpty()) return;
        Box b = cheatsBox();
        UiDraw.panel(g, b.x(), b.y(), b.w(), b.h(), UiStyle.BORDER, BORDER);
        UiDraw.text(g, mText, b.x() + b.w() / 2, b.y() + b.h() / 2, CHEATS_SIZE, UiStyle.WARNING, TextAlignment.CENTER);
    }
}
