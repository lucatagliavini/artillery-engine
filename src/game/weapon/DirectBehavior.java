package game.weapon;

import ecs.Entity;
import ecs.World;
import ecs.components.HitKind;
import ecs.components.MassComponent;
import game.Bodies;
import game.damage.Blow;
import terrain.TerrainMask;
import terrain.TerrainQuery;

/** Colpo diretto: arriva subito al primo ostacolo lungo la mira. Spinge chi colpisce o fa un piccolo buco nel terreno. */
public record DirectBehavior(WeaponParams.Direct params) implements WeaponBehavior {

    /** Schegge del buco: molte meno di un'esplosione. */
    private static final int HOLE_DEBRIS = 3;

    /**
     * Fine del colpo.
     * @param character personaggio colpito; null se terreno o niente
     * @param terrain vero se ha colpito il terreno
     */
    public record Hit(double x, double y, Entity character, boolean terrain) {
    }


    @Override
    public boolean charged() {
        return false;
    }

    @Override
    public void fire(ShotContext s, double fCharge) {
        Hit h = trace(s.world(), s.mask(), s.shooter(), s.x(), s.y(), s.aim(), this.params.range(), s.figureHeight());
        if (h.character() != null) {
            Blow b = new Blow(s.weapon().id(), Blow.teamOf(s.world(), s.shooter()), h.character(),
                    FigureHit.heightAt(s.world(), h.character(), h.y(), s.figureHeight()), 1);
            s.events().struck(h.character(), h.x(), h.y(), Math.cos(s.aim()), Math.sin(s.aim()), b);
            // La spinta dell'arma vale per la stazza normale: chi pesa di piu' vola meno, come con le esplosioni.
            double fPush = s.weapon().push() * Bodies.CHARACTER_MASS / s.world().getComponent(h.character(), MassComponent.class).fMass;
            s.events().push(s.world(), h.character(), Math.cos(s.aim()) * fPush, Math.sin(s.aim()) * fPush, s.x(), s.y(), s.explosions().maxSpeed(),
                    HitKind.DIRETTO);
        } else if (h.terrain() && s.weapon().radius() > 0) {
            s.explosions().hole(h.x(), h.y(), s.weapon().radius(), HOLE_DEBRIS);
        }
    }

    /** Segue il colpo da (x, y) fino al primo ostacolo, al massimo per fRange; chi spara non viene colpito. */
    public static Hit trace(World w, TerrainMask m, Entity mShooter, double x, double y, double fAim, double fRange, double fFigureHeight) {
        double dx = Math.cos(fAim), dy = Math.sin(fAim);
        double fWall = TerrainQuery.raycast(m, x, y, dx, dy, fRange);
        FigureHit.Target t = FigureHit.first(w, mShooter, x, y, dx, dy, Math.min(fWall, fRange), 0, fFigureHeight);
        double d = t != null ? t.distance() : Math.min(fWall, fRange);
        return new Hit(x + dx * d, y + dy * d, t == null ? null : t.character(), t == null && fWall <= fRange);
    }
}
