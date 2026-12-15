package effects;

import core.config.WaterSettings;
import effects.ParticleSprites.Art;
import effects.ParticleSystem.Kind;
import graphics.Texture;
import graphics.renderer2d.Renderer2D;

import java.util.Map;

/**********************************************************************************************
 * Disegno delle particelle in coordinate mondo:
 *  - bolle (sotto lo strato anteriore, o sopra se il liquido e' opaco): cerchio + punto di luce;
 *  - effetti di superficie (sopra l'acqua): anelli che si allargano e svaniscono, gocce;
 *  - esplosioni: sprite premoltiplicati di fumo, fuoco e luci, sempre in SRC_OVER.
 */
public final class ParticleRenderer {

    /** Quota della base negli sprite dritti, dall'alto (frazione del lato). */
    private static final double BASE = 0.88;

    private final WaterSettings mSettings;
    private final Map<Art, Texture[]> mSprites;


    /** @param mSprites una texture per variante per ogni immagine (vedi ParticleSprites.load) */
    public ParticleRenderer(WaterSettings mSettings, Map<Art, Texture[]> mSprites) {
        this.mSettings = mSettings;
        this.mSprites = mSprites;
    }

    public void drawBubbles(Renderer2D r, ParticleSystem p) {
        if ((this.mSettings.colorBubbleFill() >>> 24) != 0) {
            r.setFillColor(this.mSettings.colorBubbleFill());
            for (int i = 0; i < p.count(); i++) {
                if (p.kind(i) == Kind.BUBBLE) r.fillCircle(p.x(i), p.y(i), p.radius(i));
            }
        }
        r.setStrokeColor(this.mSettings.colorBubble());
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
            r.setStrokeColor((nAlpha << 24) | (this.mSettings.colorCrest() & 0xFFFFFF));
            double fRx = p.radius(i) + k * 10.0, fRy = fRx * 0.3;
            r.strokeOval(p.x(i) - fRx, p.y(i) - fRy, fRx * 2.0, fRy * 2.0);
        }
        r.setFillColor(this.mSettings.colorDrop());
        for (int i = 0; i < p.count(); i++) {
            if (p.kind(i) != Kind.DROP) continue;
            double fR = p.radius(i);
            r.fillOval(p.x(i) - fR * 0.8, p.y(i) - fR * 1.2, fR * 1.6, fR * 2.4);
        }
    }

    /** Fumo e polvere, poi fuoco, scintille, aloni e lampi. */
    public void drawExplosions(Renderer2D r, ParticleSystem p) {
        r.setImageSmoothing(true);
        for (int nLayer = 0; nLayer < ParticleStyle.LAYERS; nLayer++) this.drawLayer(r, p, nLayer);
        r.setAlpha(1.0);
        r.setImageSmoothing(false);
    }

    private void drawLayer(Renderer2D r, ParticleSystem p, int nLayer) {
        for (int i = 0; i < p.count(); i++) {
            ParticleStyle s = p.kind(i).style();
            if (s == null || s.layer() != nLayer) continue;
            double f = p.lifeFraction(i), fR = p.radius(i) * (1.0 + s.growth() * f);
            r.pushTransform();
            r.translate(p.x(i), p.y(i));
            r.rotate(p.rotation(i));
            r.setAlpha(s.opacity(f));
            r.drawTexture(this.mSprites.get(s.art())[p.variant(i)], -fR, s.upright() ? -2.0 * BASE * fR : -fR, 2.0 * fR, 2.0 * fR);
            r.popTransform();
        }
    }
}
