package game.weapon;

import ecs.Entity;
import ecs.GameSystem;
import ecs.Stage;
import ecs.World;
import ecs.components.CircleColliderComponent;
import ecs.components.ProjectileComponent;
import ecs.components.TransformComponent;
import ecs.systems.ExplosionSystem;
import ecs.systems.PhysicsEvents;
import ecs.systems.PhysicsEvents.Impact;
import math.Vector2D;

import java.util.ArrayList;
import java.util.List;

/**********************************************************************************************
 * Fa esplodere i proiettili al primo impatto, col terreno o con un personaggio. Quelli che escono dalla mappa o affondano li
 * toglie la fisica, senza esplosione. Va registrato prima di ExplosionSystem, che esegue l'esplosione nello stesso step.
 */
public final class ProjectileSystem implements GameSystem {

    private final PhysicsEvents mEvents;
    private final ExplosionSystem mExplosions;
    private final double fFigureHeight;
    private final List<Entity> mExploded = new ArrayList<>();


    /** @param fFigureHeight altezza di un personaggio in piedi (px) */
    public ProjectileSystem(PhysicsEvents mEvents, ExplosionSystem mExplosions, double fFigureHeight) {
        this.mEvents = mEvents;
        this.mExplosions = mExplosions;
        this.fFigureHeight = fFigureHeight;
    }

    @Override
    public Stage getStage() {
        return Stage.POST_UPDATE;
    }

    @Override
    public void update(World w, double fDeltaTime) {
        w.view(ProjectileComponent.class, TransformComponent.class).forEach((e, p, t) -> {
            // Prima i personaggi: stanno lungo la strada fatta nello step, il terreno alla fine.
            if (this.hitsCharacter(w, e, p, t.vPosition)) return;
            for (PhysicsEvents.Event v : this.mEvents.all()) {
                if (v instanceof Impact i && i.entity().equals(e)) {
                    this.explode(e, p, i.x(), i.y());
                    return;
                }
            }
            p.fLastX = t.vPosition.getX();
            p.fLastY = t.vPosition.getY();
        });
        this.mExploded.forEach(w::destroyEntity);
        this.mExploded.clear();
    }

    private boolean hitsCharacter(World w, Entity e, ProjectileComponent p, Vector2D vPos) {
        double r = w.getComponent(e, CircleColliderComponent.class).fRadius;
        double dx = vPos.getX() - p.fLastX, dy = vPos.getY() - p.fLastY, d = Math.hypot(dx, dy);
        double ux = d < 1e-9 ? 0 : dx / d, uy = d < 1e-9 ? 1 : dy / d;
        FigureHit.Target t = FigureHit.first(w, p.bLeftOwner ? null : p.mOwner, p.fLastX, p.fLastY, ux, uy, d, r, this.fFigureHeight);
        if (t != null) {
            this.explode(e, p, p.fLastX + ux * t.distance(), p.fLastY + uy * t.distance());
            return true;
        }
        if (!p.bLeftOwner) p.bLeftOwner = !FigureHit.touches(w, p.mOwner, vPos.getX(), vPos.getY(), r, this.fFigureHeight);
        return false;
    }

    private void explode(Entity e, ProjectileComponent p, double x, double y) {
        this.mExplosions.explode(x, y, p.mWeapon.radius(), p.mWeapon.push(), p.mWeapon.explosion());
        this.mExploded.add(e);
    }
}
