package effects;

import effects.ParticleSystem.Kind;
import graphics.renderer2d.Renderer2D;

/**********************************************************************************************
 * Disegno delle particelle in coordinate mondo:
 *  - bolle (sotto lo strato anteriore dell'acqua): cerchio chiaro + punto di luce;
 *  - effetti di superficie (sopra l'acqua): anelli che si allargano e svaniscono, gocce.
 */
public final class ParticleRenderer {

    public void drawBubbles(Renderer2D r, ParticleSystem p) {
        r.setStrokeColor(0xBFDCF0FF);
        r.setStrokeWidth(1.0);
        for (int i = 0; i < p.count(); i++) {
            if (p.kind(i) == Kind.BUBBLE) r.strokeCircle(p.x(i), p.y(i), p.radius(i));
        }
        r.setFillColor(0x80FFFFFF);
        for (int i = 0; i < p.count(); i++) {
            if (p.kind(i) == Kind.BUBBLE) {
                double fR = p.radius(i);
                r.fillRect(p.x(i) - fR * 0.4, p.y(i) - fR * 0.5, 1.2, 1.2);
            }
        }
    }

    public void drawSurfaceEffects(Renderer2D r, ParticleSystem p) {
        r.setStrokeWidth(1.0);
        for (int i = 0; i < p.count(); i++) {
            if (p.kind(i) != Kind.RING) continue;
            double k = Math.min(1.0, p.life(i) / ParticleSystem.RING_LIFE);
            int nAlpha = (int) Math.round(255 * 0.7 * (1.0 - k));
            r.setStrokeColor((nAlpha << 24) | 0xE6F5FF);
            double fRx = p.radius(i) + k * 10.0, fRy = fRx * 0.3;
            r.strokeOval(p.x(i) - fRx, p.y(i) - fRy, fRx * 2.0, fRy * 2.0);
        }
        r.setFillColor(0xE6BEE6FF);
        for (int i = 0; i < p.count(); i++) {
            if (p.kind(i) != Kind.DROP) continue;
            double fR = p.radius(i);
            r.fillOval(p.x(i) - fR * 0.8, p.y(i) - fR * 1.2, fR * 1.6, fR * 2.4);
        }
    }
}
