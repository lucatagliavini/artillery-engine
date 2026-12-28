package tests;

import animation.Face;
import core.config.CharacterSheet;
import graphics.puppet.Puppet;
import graphics.puppet.Puppet.Placed;
import graphics.puppet.PuppetParts;
import graphics.puppet.PuppetParts.Layer;
import graphics.puppet.PuppetParts.Part;
import graphics.puppet.PuppetParts.Sprite;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Contorni veri dei pezzi di un personaggio, per misurare nei test quanto entrano nel terreno. */
final class PuppetPoints {

    private static final int STEP = 4;

    private final Map<Part, List<double[]>> mPoints = new EnumMap<>(Part.class);

    PuppetPoints(CharacterSheet mSheet) {
        PuppetParts mParts = PuppetParts.build(mSheet, 0xFF3F73C4);
        int nLevel = PuppetParts.LEVELS.length - 1;
        for (Part p : Part.values()) {
            Sprite s = p == Part.HEAD ? mParts.head(Face.SHOCKED, nLevel) : mParts.get(p, false, nLevel);
            this.mPoints.put(p, outline(s));
        }
    }

    /** Primo e ultimo pixel opaco di ogni riga e di ogni colonna, rispetto al perno. */
    private static List<double[]> outline(Sprite s) {
        int w = s.texture().getWidth(), h = s.texture().getHeight();
        List<double[]> l = new ArrayList<>();
        for (int y = 0; y < h; y += STEP) {
            int a = 0, b = w - 1;
            while (a < w && !opaque(s, a, y)) a++;
            while (b >= a && !opaque(s, b, y)) b--;
            if (a < w) l.addAll(List.of(point(s, a, y), point(s, b, y)));
        }
        for (int x = 0; x < w; x += STEP) {
            int a = 0, b = h - 1;
            while (a < h && !opaque(s, x, a)) a++;
            while (b >= a && !opaque(s, x, b)) b--;
            if (a < h) l.addAll(List.of(point(s, x, a), point(s, x, b)));
        }
        return l;
    }

    private static boolean opaque(Sprite s, int x, int y) {
        return s.texture().getPixel(x, y) >>> 24 >= 128;
    }

    private static double[] point(Sprite s, int x, int y) {
        return new double[] {(x + 0.5 - s.pivotX()) * s.scale(), (y + 0.5 - s.pivotY()) * s.scale()};
    }

    /** Punto piu' basso rispetto al terreno: positivo se dentro, negativo se tutta la figura e' sospesa. */
    double depth(List<Placed> l, Puppet.Ground g) {
        double fMax = Double.NEGATIVE_INFINITY;
        for (Placed q : l) {
            if (q.layer() != Layer.FULL) continue;
            double c = Math.cos(q.angle()), s = Math.sin(q.angle());
            for (double[] v : this.mPoints.get(q.part())) {
                fMax = Math.max(fMax, q.y() + v[0] * s + v[1] * c - g.at(q.x() + v[0] * c - v[1] * s));
            }
        }
        return fMax;
    }
}
