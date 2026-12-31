package game.weapon;

import ecs.Entity;
import ecs.components.GravityComponent;
import game.Bodies;

/** Arma lanciata: piu' si carica e piu' forte e' il braccio, piu' parte veloce; vola con la fisica ed esplode al primo impatto. */
public record ThrownBehavior(WeaponParams.Thrown params) implements WeaponBehavior {

    @Override
    public boolean charged() {
        return true;
    }

    @Override
    public void fire(ShotContext s, double fCharge) {
        double v = this.params.speedMax() * s.arm() * fCharge;
        Entity e = Bodies.projectile(s.world(), s.x(), s.y(), Math.cos(s.aim()) * v, Math.sin(s.aim()) * v, s.weapon(), s.shooter(), this.params.wind());
        s.world().getComponent(e, GravityComponent.class).fScale = this.params.gravity();
    }
}
