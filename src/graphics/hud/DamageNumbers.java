package graphics.hud;

import core.config.DamageRules.Zone;
import ecs.systems.PhysicsEvents.Hurt;
import graphics.renderer2d.Renderer2D;
import graphics.ui.UiStyle;
import javafx.scene.text.TextAlignment;

import java.util.ArrayList;
import java.util.List;

/** Numeri dei danni che salgono sopra chi e' stato colpito, in coordinate mondo; alla testa piu' grandi e arancioni. */
public final class DamageNumbers {

    /** Durata (s) e parte finale in cui svanisce. */
    private static final double LIFETIME = 1.0, FADE = 0.35;
    /** Salita (px/s) e distanza minima tra i numeri dello stesso personaggio (px). */
    private static final double SPEED = 30.0, SPACING = 18.0;
    private static final double SIZE = 20, HEAD_SIZE = 28, OUTLINE = 3;
    private static final int COLOR = UiStyle.TEXT, HEAD_COLOR = 0xFFFF8A1E, OUTLINE_COLOR = 0xFF301408;

    private static final class Item {
        final Hurt hurt;
        double fAge = 0.0;
        /** Quanto e' salito finora (px). */
        double fOffset = 0.0;

        Item(Hurt h) {
            this.hurt = h;
        }

        double y() {
            return this.hurt.y() - this.fOffset;
        }
    }

    /** Dal piu' vecchio al piu' recente. */
    private final List<Item> mItems = new ArrayList<>();


    /** Numero nuovo: quelli dello stesso personaggio ancora vicini salgono per fargli posto. */
    public void add(Hurt h) {
        double fTop = h.y();
        for (Item i : this.mItems.reversed()) {
            if (!i.hurt.entity().equals(h.entity())) continue;
            fTop = Math.min(fTop - SPACING, i.y());
            i.fOffset = i.hurt.y() - fTop;
        }
        this.mItems.add(new Item(h));
    }

    public void step(double fDt) {
        for (Item i : this.mItems) {
            i.fAge += fDt;
            i.fOffset += SPEED * fDt;
        }
        this.mItems.removeIf(i -> i.fAge >= LIFETIME);
    }

    public int count() {
        return this.mItems.size();
    }

    /** Quanto e' salito il numero i, dal piu' vecchio (px). */
    public double yOffset(int i) {
        return this.mItems.get(i).fOffset;
    }

    /** Da chiamare con la camera attiva. */
    public void draw(Renderer2D r) {
        if (this.mItems.isEmpty()) return;
        r.setTextAlign(TextAlignment.CENTER);
        r.setStrokeWidth(OUTLINE);
        for (Item i : this.mItems) {
            boolean bHead = i.hurt.zone() == Zone.HEAD;
            double fAlpha = Math.min(1, (LIFETIME - i.fAge) / FADE);
            String mText = String.valueOf(i.hurt.amount());
            r.setFont(UiStyle.text(bHead ? HEAD_SIZE : SIZE));
            r.setStrokeColor(faded(OUTLINE_COLOR, fAlpha));
            r.strokeText(mText, i.hurt.x(), i.y());
            r.setFillColor(faded(bHead ? HEAD_COLOR : COLOR, fAlpha));
            r.drawText(mText, i.hurt.x(), i.y());
        }
        r.setTextAlign(TextAlignment.LEFT);
    }

    private static int faded(int iArgb, double fAlpha) {
        return (int) Math.round(255 * fAlpha) << 24 | iArgb & 0xFFFFFF;
    }
}
