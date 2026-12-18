package ecs.systems;

import ecs.GameSystem;
import ecs.Stage;
import ecs.World;
import ecs.components.CircleColliderComponent;
import ecs.components.DebrisComponent;
import ecs.components.SleepComponent;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;

/** Fa girare le schegge: in aria a velocita' costante, a contatto col terreno rotolano. Solo aspetto, la fisica resta un cerchio. */
public final class DebrisSpinSystem implements GameSystem {

    @Override
    public Stage getStage() {
        return Stage.POST_UPDATE;
    }

    @Override
    public void update(World w, double fDeltaTime) {
        w.view(DebrisComponent.class, TransformComponent.class).forEach((e, d, t) -> {
            if (w.getComponent(e, SleepComponent.class).bAsleep) return;
            CircleColliderComponent c = w.getComponent(e, CircleColliderComponent.class);
            if (c.bContact) d.fSpin = w.getComponent(e, VelocityComponent.class).vVelocity.getX() / c.fRadius;
            t.fRotation += d.fSpin * fDeltaTime;
        });
    }
}
