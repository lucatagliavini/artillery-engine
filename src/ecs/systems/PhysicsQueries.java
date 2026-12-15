package ecs.systems;

import ecs.World;
import ecs.components.CircleColliderComponent;
import ecs.components.SleepComponent;
import ecs.components.VelocityComponent;

/** Interrogazioni sullo stato fisico del mondo. */
public final class PhysicsQueries {

    private PhysicsQueries() {
    }

    /** Vero se ogni corpo dinamico e' addormentato (o non ce ne sono). */
    public static boolean isSettled(World mWorld) {
        return awakeCount(mWorld) == 0;
    }

    /** Corpi dinamici svegli; chi non ha SleepComponent e' sempre sveglio. */
    public static int awakeCount(World mWorld) {
        int[] mCount = {0};
        mWorld.view(VelocityComponent.class, CircleColliderComponent.class).forEach((mEntity, mVelocity, mCollider) -> {
            SleepComponent mSleep = mWorld.getComponent(mEntity, SleepComponent.class);
            if (mSleep == null || !mSleep.bAsleep) mCount[0]++;
        });
        return mCount[0];
    }
}
