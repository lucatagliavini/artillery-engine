package effects;

import graphics.renderer2d.Camera2D;
import math.Vector2D;
import water.WaterSurface;

/** Luci della scena per la LightMap: particelle secondo il loro ParticleStyle e liquidi luminosi (design sez. 5.14). */
public final class LightSources {


    private LightSources() {
    }

    /** Aggiunge alla mappa le luci viste dalla camera; fViewW e fViewH sono le misure virtuali dello schermo. */
    public static void collect(LightMap l, ParticleSystem p, WaterSurface w, Camera2D c, double fViewW, double fViewH) {
        for (int i = 0; i < p.count(); i++) {
            ParticleStyle s = p.kind(i).style();
            if (s == null || s.lightReach() <= 0) continue;
            Vector2D vScreen = c.worldToScreen(p.x(i), p.y(i), fViewW, fViewH);
            l.addLight(vScreen.getX(), vScreen.getY(), p.radius(i) * s.lightReach() * c.getZoom(), s.light(p.lifeFraction(i)));
        }
        double fReach = w.settings().lightReach();
        if (fReach <= 0) return;
        // La camera del gioco non ruota: la x di mondo dipende solo dalla x di schermo.
        l.addGlowBelow(x -> {
            double fWorldX = c.screenToWorld(x, 0, fViewW, fViewH).getX();
            return c.worldToScreen(fWorldX, w.surfaceY(fWorldX), fViewW, fViewH).getY();
        }, fReach * c.getZoom());
    }
}
