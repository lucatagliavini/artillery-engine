package effects.climate;

import effects.climate.ClimateDef.Element;
import graphics.Texture;
import graphics.renderer2d.Renderer2D;

import java.util.Map;

/** Disegna gli elementi dell'aria in coordinate dello schermo virtuale, sempre in SRC_OVER. Va chiamato senza camera applicata. */
public final class AmbientRenderer {

    private final Map<Element, Texture[]> mSprites;


    /** @param mSprites da ClimateSprites.loadAll, per lo stesso clima del campo da disegnare */
    public AmbientRenderer(Map<Element, Texture[]> mSprites) {
        this.mSprites = mSprites;
    }

    /** Strato lontano: tra lo sfondo e il terreno. */
    public void drawBack(Renderer2D r, AmbientField a) {
        for (int i = 0; i < a.count(); i++) if (!a.front(i)) this.draw(r, a, i);
        r.setAlpha(1.0);
    }

    /**
     * Strato vicino, davanti a terreno e personaggi.
     * @param bGlow solo gli elementi luminosi (sopra il buio) o solo gli altri (sotto)
     */
    public void drawFront(Renderer2D r, AmbientField a, boolean bGlow) {
        for (int i = 0; i < a.count(); i++) if (a.front(i) && a.element(i).glow() == bGlow) this.draw(r, a, i);
        r.setAlpha(1.0);
    }

    private void draw(Renderer2D r, AmbientField a, int i) {
        double fAlpha = a.alpha(i);
        if (fAlpha <= 0) return;
        Texture[] mVariants = this.mSprites.get(a.element(i));
        double h = a.size(i), w = h * a.length(i);
        r.pushTransform();
        r.translate(a.x(i), a.y(i));
        r.rotate(a.angle(i));
        r.setAlpha(fAlpha);
        r.drawTexture(mVariants[i % mVariants.length], -w / 2, -h / 2, w, h);
        r.popTransform();
    }
}
