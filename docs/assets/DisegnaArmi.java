import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**********************************************************************************************
 * Attrezzo, non parte del gioco: disegna a codice le immagini di Spara-Ticket e Reboot del Capo (arma, proiettile,
 * fiammata) nello stile dei fogli dei personaggi: colori piatti, un tono d'ombra, contorno marrone, fondo magenta.
 * Uso: java docs/assets/DisegnaArmi.java resources/weapons
 */
public class DisegnaArmi {

    private static final Color MAGENTA = new Color(0xFF00FF), OUTLINE = new Color(0x4A2008);
    private static final float LINE = 20;

    private final BufferedImage mImage;
    private final Graphics2D g;


    private DisegnaArmi(int w, int h) {
        this.mImage = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        this.g = this.mImage.createGraphics();
        this.g.setColor(MAGENTA);
        this.g.fillRect(0, 0, w, h);
        this.g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        this.g.setStroke(new BasicStroke(LINE, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    }

    public static void main(String[] args) throws IOException {
        File mRoot = new File(args[0]);
        ticketRifle().save(new File(mRoot, "spara_ticket/arma.png"));
        flash().save(new File(mRoot, "spara_ticket/sparo.png"));
        bossTube().save(new File(mRoot, "reboot_del_capo/arma.png"));
        boot().save(new File(mRoot, "reboot_del_capo/proiettile.png"));
        flash().save(new File(mRoot, "reboot_del_capo/sparo.png"));
    }

    private void save(File f) throws IOException {
        this.g.dispose();
        ImageIO.write(this.mImage, "png", f);
        System.out.println(f);
    }

    /** Forma piena, ombra nella parte sotto fShadowY, contorno. */
    private void part(Shape s, int iColor, int iShadow, double fShadowY) {
        this.g.setColor(new Color(iColor));
        this.g.fill(s);
        Area a = new Area(s);
        a.intersect(new Area(new Rectangle2D.Double(0, fShadowY, 4000, 4000)));
        this.g.setColor(new Color(iShadow));
        this.g.fill(a);
        this.g.setColor(OUTLINE);
        this.g.draw(s);
    }

    private static Shape round(double x, double y, double w, double h, double r) {
        return new RoundRectangle2D.Double(x, y, w, h, r, r);
    }

    private static Shape circle(double x, double y, double r) {
        return new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r);
    }

    private static Shape poly(double... p) {
        Path2D s = new Path2D.Double();
        s.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) s.lineTo(p[i], p[i + 1]);
        s.closePath();
        return s;
    }

    /** Stampante di ticket con calcio di legno e canna. */
    private static DisegnaArmi ticketRifle() {
        DisegnaArmi d = new DisegnaArmi(1120, 560);
        d.part(poly(60, 200, 330, 170, 330, 290, 190, 310, 80, 370), 0xC98A4B, 0x9E6530, 275);
        d.part(poly(350, 300, 460, 300, 430, 470, 320, 470), 0xC98A4B, 0x9E6530, 410);
        d.part(round(720, 150, 300, 84, 24), 0x8E99A8, 0x687382, 196);
        d.part(round(990, 130, 70, 124, 24), 0x5A6472, 0x434C58, 200);
        // Striscia di ticket che esce da sotto.
        d.part(poly(560, 290, 700, 290, 730, 400, 690, 500, 560, 470, 590, 390), 0xFFF4DC, 0xE3D3B0, 430);
        d.g.draw(new java.awt.geom.Line2D.Double(590, 385, 725, 395));
        d.part(round(290, 110, 470, 210, 50), 0x5A6472, 0x434C58, 240);
        d.part(round(350, 70, 190, 60, 24), 0x8E99A8, 0x687382, 105);
        d.part(round(520, 160, 180, 50, 20), 0x2B3038, 0x2B3038, 200);
        d.part(circle(400, 205, 42), 0xFF8A1E, 0xD96A0C, 220);
        return d;
    }

    /** Tubo d'ottone imbottito in pelle, col pulsante rosso. */
    private static DisegnaArmi bossTube() {
        DisegnaArmi d = new DisegnaArmi(1200, 600);
        d.part(poly(430, 340, 540, 340, 510, 530, 400, 530), 0xA65F33, 0x7E4422, 460);
        d.part(round(590, 95, 130, 70, 30), 0xE4372A, 0xB3241B, 135);
        d.part(round(130, 180, 900, 180, 40), 0xF0B93C, 0xC98F22, 295);
        d.part(poly(1000, 190, 1120, 120, 1120, 420, 1000, 350), 0xF0B93C, 0xC98F22, 310);
        d.part(round(1095, 105, 50, 330, 40), 0xFFD76A, 0xC98F22, 310);
        d.part(round(330, 150, 480, 240, 60), 0x8A4B2A, 0x673419, 310);
        // Cuciture del cuoio, come una poltrona.
        for (int x = 430; x <= 710; x += 140) d.part(circle(x, 240, 26), 0xF0B93C, 0xC98F22, 246);
        d.part(round(60, 130, 110, 280, 60), 0x8A4B2A, 0x673419, 310);
        return d;
    }

    /** Stivale che vola di punta, con le alette al tacco. */
    private static DisegnaArmi boot() {
        DisegnaArmi d = new DisegnaArmi(620, 560);
        d.part(poly(150, 200, 60, 130, 60, 270, 150, 300), 0xF0B93C, 0xC98F22, 220);
        Path2D s = new Path2D.Double();
        s.moveTo(140, 90);
        s.lineTo(330, 90);
        s.lineTo(335, 240);
        s.curveTo(430, 245, 540, 270, 550, 400);
        s.lineTo(140, 400);
        s.closePath();
        d.part(s, 0xA65F33, 0x7E4422, 330);
        d.part(round(120, 60, 230, 70, 30), 0xC98A4B, 0x9E6530, 100);
        d.part(poly(130, 390, 560, 390, 560, 440, 300, 440, 290, 480, 130, 480), 0x4B3A33, 0x4B3A33, 480);
        return d;
    }

    /** Vampata, stella, vampata che si rompe, fumo: quattro fotogrammi aperti verso destra. */
    private static DisegnaArmi flash() {
        DisegnaArmi d = new DisegnaArmi(1500, 460);
        d.burst(60, 230, 160, 70, 0xFFE36B, 0xFFFFFF);
        d.burst(300, 230, 420, 170, 0xFF9A1F, 0xFFE36B);
        d.burst(800, 230, 320, 110, 0xE4572E, 0xFFB03A);
        Area a = new Area(circle(1250, 230, 50));
        a.add(new Area(circle(1320, 190, 66)));
        a.add(new Area(circle(1385, 240, 58)));
        a.add(new Area(circle(1310, 270, 56)));
        d.part(a, 0xB9B9B9, 0x929292, 265);
        return d;
    }

    private void burst(double x, double y, double w, double r, int iColor, int iCore) {
        this.part(star(x, y, w, r), iColor, iColor, 4000);
        this.g.setColor(new Color(iCore));
        this.g.fill(star(x + w * 0.1, y, w * 0.6, r * 0.5));
    }

    private static Shape star(double x, double y, double w, double r) {
        return poly(x, y, x + w * 0.12, y - r * 0.45, x + w * 0.2, y - r, x + w * 0.42, y - r * 0.5, x + w * 0.68, y - r * 0.72, x + w * 0.7, y - r * 0.3,
                x + w, y, x + w * 0.7, y + r * 0.3, x + w * 0.68, y + r * 0.72, x + w * 0.42, y + r * 0.5, x + w * 0.2, y + r, x + w * 0.12, y + r * 0.45);
    }
}
