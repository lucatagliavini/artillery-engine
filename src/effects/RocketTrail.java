package effects;

import ecs.World;
import ecs.components.ProjectileComponent;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;
import effects.ParticleSystem.Kind;
import game.weapon.WeaponParams;
import math.Vector2D;
import water.WaterSurface;

import java.util.Random;

/** Fiamma e fumo dietro ai colpi con la scia (trail=true in arma.properties). Solo effetto; sott'acqua si spegne. */
public final class RocketTrail {

    /** Particelle al secondo. */
    private static final double FIRE_RATE = 150, SMOKE_RATE = 70;
    /** Distanza dal centro del colpo all'ugello (px). */
    private static final double TAIL = 11;
    /** L'ugello sta piu' in basso del centro, a immagine dritta (px). */
    private static final double NOZZLE_DROP = 3.3;
    /** Velocita' della fiamma all'indietro (px/s). */
    private static final double JET = 90;

    private double fFire = 0.0;
    private double fSmoke = 0.0;


    /** Da chiamare dopo ogni step del mondo. */
    public void step(double fDt, World mWorld, ParticleSystem p, WaterSurface mWater) {
        mWorld.view(ProjectileComponent.class, TransformComponent.class).forEach((e, c, t) -> {
            if (!(c.mWeapon.params() instanceof WeaponParams.Thrown a) || !a.trail()) return;
            Vector2D v = mWorld.getComponent(e, VelocityComponent.class).vVelocity;
            double fSpeed = Math.hypot(v.getX(), v.getY());
            double x = t.vPosition.getX(), y = t.vPosition.getY();
            if (fSpeed < 1e-6 || mWater.isUnderwater(x, y)) return;
            double dx = v.getX() / fSpeed, dy = v.getY() / fSpeed;
            // Verso sinistra l'immagine e' specchiata (WeaponRenderSystem): il suo basso resta in basso.
            double fSide = dx < 0 ? -NOZZLE_DROP : NOZZLE_DROP;
            this.emit(fDt, p, x - dy * fSide, y + dx * fSide, dx, dy, fSpeed);
        });
    }

    /** @param dx verso del volo (unitario), con dy */
    private void emit(double fDt, ParticleSystem p, double x, double y, double dx, double dy, double fSpeed) {
        Random r = p.random();
        for (this.fFire += FIRE_RATE * fDt; this.fFire >= 1; this.fFire--) {
            // Sparse lungo la strada fatta nello step, altrimenti a piena velocita' si vedrebbero i grumi.
            double d = TAIL + r.nextDouble() * fSpeed * fDt;
            p.emitEffect(Kind.FIRE, x - dx * d, y - dy * d, -dx * JET, -dy * JET, 3.5 + r.nextDouble() * 2, 0.10 + r.nextDouble() * 0.08);
        }
        for (this.fSmoke += SMOKE_RATE * fDt; this.fSmoke >= 1; this.fSmoke--) {
            double d = TAIL + 4 + r.nextDouble() * fSpeed * fDt;
            p.emitEffect(Kind.SMOKE, x - dx * d, y - dy * d, -dx * 20, -dy * 20, 5 + r.nextDouble() * 3, 0.7 + r.nextDouble() * 0.5);
        }
    }
}
