package effects;

import core.config.WaterSettings;
import effects.ParticleSystem.Kind;
import graphics.Texture;
import graphics.renderer2d.Renderer2D;

/**********************************************************************************************
 * Disegno delle particelle in coordinate mondo:
 *  - bolle (sotto lo strato anteriore, o sopra se il liquido e' opaco): cerchio + punto di luce;
 *  - effetti di superficie (sopra l'acqua): anelli che si allargano e svaniscono, gocce;
 *  - esplosioni: sprite premoltiplicati di fumo, fuoco e luci, sempre in SRC_OVER.
 */
public final class ParticleRenderer {

    private final WaterSettings mSettings;
    private final Texture[] mSmoke;
    private final Texture[] mDust;
    private final Texture[] mFire;
    private final Texture mSpark;
    private final Texture mFlash;


    /** Gli array contengono una texture per variante (vedi ParticleSprites). */
    public ParticleRenderer(WaterSettings mSettings, Texture[] mSmoke, Texture[] mDust, Texture[] mFire, Texture mSpark, Texture mFlash) {
        this.mSettings = mSettings;
        this.mSmoke = mSmoke;
        this.mDust = mDust;
        this.mFire = mFire;
        this.mSpark = mSpark;
        this.mFlash = mFlash;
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
        this.drawSprites(r, p, Kind.SMOKE, Kind.DUST);
        this.drawSprites(r, p, Kind.FIRE, null);
        this.drawSprites(r, p, Kind.SPARK, null);
        this.drawSprites(r, p, Kind.GLOW, null);
        this.drawSprites(r, p, Kind.FLASH, null);
        r.setAlpha(1.0);
        r.setImageSmoothing(false);
    }

    private void drawSprites(Renderer2D r, ParticleSystem p, Kind mFirst, Kind mSecond) {
        for (int i = 0; i < p.count(); i++) {
            Kind k = p.kind(i);
            if (k != mFirst && k != mSecond) continue;
            double f = p.lifeFraction(i), fR = p.radius(i) * (1.0 + 0.9 * f);
            r.pushTransform();
            r.translate(p.x(i), p.y(i));
            r.rotate(p.rotation(i));
            r.setAlpha(opacity(k, f));
            r.drawTexture(this.sprite(k, p.variant(i)), -fR, -fR, 2.0 * fR, 2.0 * fR);
            r.popTransform();
        }
    }

    private Texture sprite(Kind k, int nVariant) {
        return switch (k) {
            case SMOKE -> this.mSmoke[nVariant];
            case DUST -> this.mDust[nVariant];
            case FIRE -> this.mFire[nVariant];
            case SPARK -> this.mSpark;
            default -> this.mFlash;
        };
    }

    /** Opacita' secondo la vita trascorsa f (0-1). */
    private static double opacity(Kind k, double f) {
        return switch (k) {
            case FIRE -> 1.0 - f * f;
            case SMOKE, DUST -> 0.75 * Math.min(1.0, f / 0.15) * (1.0 - f);
            case GLOW -> 0.35 * (1.0 - f);
            default -> 1.0 - f;
        };
    }
}
