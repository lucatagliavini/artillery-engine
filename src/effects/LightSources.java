package effects;

import graphics.renderer2d.Camera2D;
import math.Vector2D;
import water.WaterSurface;

/** Luci della scena per la LightMap: aloni e braci, lampi, fuoco e liquidi luminosi (design sez. 5.14). */
public final class LightSources {

    /** Raggio della luce rispetto al raggio della particella. */
    private static final double GLOW_REACH = 1.6;
    private static final double FLASH_REACH = 2.5;
    private static final double FIRE_REACH = 3.0;
    /** Bassa: in un'esplosione le fiamme sono molte e vicine. */
    private static final double FIRE_INTENSITY = 0.35;


    private LightSources() {
    }

    /** Aggiunge alla mappa le luci viste dalla camera; fViewW e fViewH sono le misure virtuali dello schermo. */
    public static void collect(LightMap l, ParticleSystem p, WaterSurface w, Camera2D c, double fViewW, double fViewH) {
        for (int i = 0; i < p.count(); i++) {
            double f = p.lifeFraction(i);
            switch (p.kind(i)) {
                case GLOW -> addParticle(l, p, i, c, fViewW, fViewH, GLOW_REACH, 1.0 - f);
                case FLASH -> addParticle(l, p, i, c, fViewW, fViewH, FLASH_REACH, 1.0 - f);
                case FIRE -> addParticle(l, p, i, c, fViewW, fViewH, FIRE_REACH, FIRE_INTENSITY * (1.0 - f * f));
                default -> {
                }
            }
        }
        double fReach = w.settings().lightReach();
        if (fReach <= 0) return;
        // La camera del gioco non ruota: la x di mondo dipende solo dalla x di schermo.
        l.addGlowBelow(x -> {
            double fWorldX = c.screenToWorld(x, 0, fViewW, fViewH).getX();
            return c.worldToScreen(fWorldX, w.surfaceY(fWorldX), fViewW, fViewH).getY();
        }, fReach * c.getZoom());
    }

    private static void addParticle(LightMap l, ParticleSystem p, int i, Camera2D c, double fViewW, double fViewH,
                                    double fReach, double fIntensity) {
        Vector2D vScreen = c.worldToScreen(p.x(i), p.y(i), fViewW, fViewH);
        l.addLight(vScreen.getX(), vScreen.getY(), p.radius(i) * fReach * c.getZoom(), fIntensity);
    }
}
