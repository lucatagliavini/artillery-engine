package ecs.systems;

import ecs.Entity;
import ecs.GameSystem;
import ecs.Stage;
import ecs.World;
import ecs.components.LifetimeComponent;

import java.util.ArrayList;
import java.util.List;

/** Distrugge le entity la cui vita residua e' finita. */
public final class LifetimeSystem implements GameSystem {

    private final List<Entity> mExpired = new ArrayList<>();


    @Override
    public Stage getStage() {
        return Stage.POST_UPDATE;
    }

    @Override
    public void update(World mWorld, double fDeltaTime) {
        mWorld.each(LifetimeComponent.class, (mEntity, mLifetime) -> {
            mLifetime.fRemaining -= fDeltaTime;
            if (mLifetime.fRemaining <= 0) this.mExpired.add(mEntity);
        });
        this.mExpired.forEach(mWorld::destroyEntity);
        this.mExpired.clear();
    }
}
