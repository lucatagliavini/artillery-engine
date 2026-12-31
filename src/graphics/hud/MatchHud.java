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
 * Squadre e tempo del turno, sempre visibili (coordinate virtuali): una colonna per lato col nome della squadra e
 * testa, nome e vita di ognuno, una freccia verso chi e' di turno, l'orologio in alto al centro e sotto i trucchi attivi.
 */
public final class MatchHud {

    /** Rettangolo in coordinate virtuali. */
    public record Box(double x, double y, double w, double h) {}

    private static final double ROW_WIDTH = 220, ROW_HEIGHT = 40, ROW_STEP = 44;
    private static final double TITLE_HEIGHT = 26, TITLE_STEP = 30, TITLE_SIZE = 17;
    /** Distanza dalla riga della freccia verso chi e' di turno (px). */
    private static final double ARROW_GAP = 8;
    private static final double HEAD = 36, HEAD_INSET = 2, TEXT_INSET = 46, NAME_WIDTH = 164, NAME_Y = 14, NAME_SIZE = 16;
    private static final double BAR_LENGTH = 150, BAR_HEIGHT = 13, BAR_Y = 24, HEALTH_SIZE = 11;
    private static final int BAR = 0xFF7BC74D;
    private static final double BORDER = 2, ACTIVE_BORDER = 3, DEAD_ALPHA = 0.35;
    private static final double CLOCK_WIDTH = 128, CLOCK_HEIGHT = 48, CLOCK_SIZE = 32, LOW_TIME = 5;
    private static final double WINDOW_WIDTH = 88, WINDOW_HEIGHT = 32, WINDOW_SIZE = 20, WINDOW_GAP = 4;
    private static final double CHEATS_WIDTH = 250, CHEATS_HEIGHT = 26, CHEATS_GAP = 6, CHEATS_SIZE = 14;

    private final Squads mSquads;
    private final List<TeamSettings> mTeams;
    private final PuppetCast mCast;
    /** Vita mostrata dalle barre, per squadra e componente. */
    private final double[][] fShown;
    /** Nomi accorciati allo spazio, misurati al primo disegno. */
    private final String[][] mNames;
    private final String[] mTitles;
    /** Tempo trascorso, per l'oscillazione della freccia (s). */
    private double fTime = 0.0;


    /** @param mCast pezzi dei personaggi, per le teste; serve solo per disegnare */
    public MatchHud(Squads mSquads, List<TeamSettings> mTeams, PuppetCast mCast) {
        this.mSquads = mSquads;
        this.mTeams = mTeams;
        this.mCast = mCast;
        this.fShown = new double[mTeams.size()][];
        this.mNames = new String[mTeams.size()][];
        this.mTitles = new String[mTeams.size()];
        for (int t = 0; t < this.fShown.length; t++) {
            this.fShown[t] = mSquads.members(t).stream().mapToDouble(Member::max).toArray();
            this.mNames[t] = new String[this.fShown[t].length];
        }
    }

    /** Le barre scendono verso la vita vera, una vita massima al secondo. */
    public void step(double dt) {
        this.fTime += dt;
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

    /** Scritta sulla barra: vita mostrata, arrotondata in su, e massima. */
    public static String health(double fShown, int nMax) {
        return (int) Math.ceil(fShown - 1e-6) + " / " + nMax;
    }

    /** Si aspetta il colpo successivo. @param fWindow secondi rimasti, NaN se no */
    public static boolean hasWindow(double fWindow) {
        return !Double.isNaN(fWindow);
    }

    /** Nome della squadra, in cima alla colonna: la prima a sinistra, la seconda a destra. */
    public static Box title(int nTeam) {
        return new Box(nTeam == 0 ? UiStyle.MARGIN : UiStyle.WIDTH - UiStyle.MARGIN - ROW_WIDTH, UiStyle.MARGIN, ROW_WIDTH, TITLE_HEIGHT);
    }

    /** Riga i di una squadra, sotto il nome. */
    public static Box row(int nTeam, int i) {
        return new Box(title(nTeam).x(), UiStyle.MARGIN + TITLE_STEP + i * ROW_STEP, ROW_WIDTH, ROW_HEIGHT);
    }

    /** Freccia verso la riga i, dal lato interno dello schermo; compreso lo spazio in cui oscilla. */
    public static Box arrow(int nTeam, int i) {
        Box b = row(nTeam, i);
        double w = UiDraw.ARROW_LENGTH + UiDraw.ARROW_SWAY;
        return new Box(nTeam == 0 ? b.x() + b.w() + ARROW_GAP : b.x() - ARROW_GAP - w, b.y() + (b.h() - UiDraw.ARROW_BASE) / 2, w, UiDraw.ARROW_BASE);
    }

    public static Box clockBox() {
        return new Box((UiStyle.WIDTH - CLOCK_WIDTH) / 2, UiStyle.MARGIN, CLOCK_WIDTH, CLOCK_HEIGHT);
    }

    /** Secondo timer, sotto l'orologio: tempo per il colpo successivo. */
    public static Box windowBox() {
        return new Box((UiStyle.WIDTH - WINDOW_WIDTH) / 2, UiStyle.MARGIN + CLOCK_HEIGHT + WINDOW_GAP, WINDOW_WIDTH, WINDOW_HEIGHT);
    }

    /** @param bWindow c'e' il secondo timer: i trucchi vanno sotto */
    public static Box cheatsBox(boolean bWindow) {
        Box b = bWindow ? windowBox() : clockBox();
        return new Box((UiStyle.WIDTH - CHEATS_WIDTH) / 2, b.y() + b.h() + CHEATS_GAP, CHEATS_WIDTH, CHEATS_HEIGHT);
    }

    /**
     * @param fSeconds secondi rimasti nel turno
     * @param fWindow secondi per il colpo successivo; NaN = non se ne aspetta
     */
    public void draw(Renderer2D g, double fSeconds, double fWindow, WeaponRules r) {
        UiDraw.push(g);
        List<List<Member>> l = new ArrayList<>();
        for (int t = 0; t < this.mTeams.size(); t++) l.add(this.mSquads.members(t));
        for (int t = 0; t < l.size(); t++) {
            this.drawTitle(g, t);
            for (int i = 0; i < l.get(t).size(); i++) {
                this.drawRow(g, t, i, l.get(t).get(i));
                if (l.get(t).get(i).active()) this.drawArrow(g, t, i);
            }
        }
        drawClock(g, clockBox(), CLOCK_SIZE, fSeconds, r.infiniteTime(), low(fSeconds));
        // Dura meno del limite del rosso: resterebbe sempre rosso.
        if (hasWindow(fWindow)) drawClock(g, windowBox(), WINDOW_SIZE, fWindow, r.infiniteTime(), false);
        drawCheats(g, cheats(r), cheatsBox(hasWindow(fWindow)));
        g.popTransform();
    }

    private void drawTitle(Renderer2D g, int nTeam) {
        Box b = title(nTeam);
        if (this.mTitles[nTeam] == null) {
            this.mTitles[nTeam] = UiDraw.fit(this.mTeams.get(nTeam).name(), b.w() - 2 * UiStyle.MARGIN, s -> UiDraw.width(s, UiStyle.text(TITLE_SIZE)));
        }
        g.setFillColor(this.mTeams.get(nTeam).color());
        g.fillRoundRect(b.x(), b.y(), b.w(), b.h(), UiStyle.ARC, UiStyle.ARC);
        UiDraw.border(g, b.x(), b.y(), b.w(), b.h(), UiStyle.BORDER, BORDER);
        UiDraw.text(g, this.mTitles[nTeam], b.x() + b.w() / 2, b.y() + b.h() / 2, TITLE_SIZE, UiStyle.TEXT, TextAlignment.CENTER);
    }

    private void drawArrow(Renderer2D g, int nTeam, int i) {
        Box b = arrow(nTeam, i);
        UiDraw.arrow(g, nTeam == 0 ? b.x() : b.x() + b.w(), b.y() + b.h() / 2, nTeam == 0 ? -1 : 1, 0, this.fTime, this.mTeams.get(nTeam).color());
    }

    private void drawRow(Renderer2D g, int nTeam, int i, Member m) {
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
        double fBarX = bRight ? fTextX - BAR_LENGTH : fTextX, fHealth = this.fShown[nTeam][i];
        UiDraw.bar(g, fBarX, b.y() + BAR_Y, BAR_LENGTH, BAR_HEIGHT, fHealth / m.max(), BAR, bRight);
        UiDraw.outlined(g, health(fHealth, m.max()), fBarX + BAR_LENGTH / 2, b.y() + BAR_Y + BAR_HEIGHT / 2, HEALTH_SIZE, UiStyle.TEXT, UiStyle.BORDER);
        g.popTransform();
    }

    /** Testa centrata in (cx, cy), specchiata per la squadra di destra: le due squadre si guardano. */
    private void drawHead(Renderer2D g, int nTeam, Member m, double cx, double cy, boolean bMirrored) {
        PuppetParts p = this.mCast.get(nTeam, m.sheet());
        // Il livello piu' piccolo che non va ingrandito sullo schermo.
        double fPixels = HEAD * g.getViewport().getScale() * g.getViewport().getVirtualWidth() / UiStyle.WIDTH;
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

    private static void drawClock(Renderer2D g, Box b, double fSize, double fSeconds, boolean bInfinite, boolean bLow) {
        g.setFillColor(UiStyle.LCD_BACK);
        g.fillRoundRect(b.x(), b.y(), b.w(), b.h(), UiStyle.ARC, UiStyle.ARC);
        UiDraw.border(g, b.x(), b.y(), b.w(), b.h(), UiStyle.BORDER, ACTIVE_BORDER);
        UiDraw.clock(g, clock(fSeconds, bInfinite), b.x() + b.w() / 2, b.y() + b.h() / 2, fSize,
                !bInfinite && bLow ? UiStyle.LCD_LOW : UiStyle.LCD_ON);
    }

    private static void drawCheats(Renderer2D g, String mText, Box b) {
        if (mText.isEmpty()) return;
        UiDraw.panel(g, b.x(), b.y(), b.w(), b.h(), UiStyle.BORDER, BORDER);
        UiDraw.text(g, mText, b.x() + b.w() / 2, b.y() + b.h() / 2, CHEATS_SIZE, UiStyle.WARNING, TextAlignment.CENTER);
    }
}
