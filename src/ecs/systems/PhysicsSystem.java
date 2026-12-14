package ecs.systems;

import ecs.Entity;
import ecs.GameSystem;
import ecs.Stage;
import ecs.World;
import ecs.components.PhysicsBodyComponent;
import ecs.components.TransformComponent;
import math.physics.body.RigidBody;
import math.physics.world.PhysicsWorld;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class PhysicsSystem implements GameSystem {

    private final PhysicsWorld mPhysicsWorld;
    private final Map<Entity, RigidBody> mKnownBodies;

    public PhysicsSystem() {
        this(new PhysicsWorld());
    }

    public PhysicsSystem(PhysicsWorld mPhysicsWorld) {
        this.mPhysicsWorld = mPhysicsWorld;
        this.mKnownBodies = new HashMap<>();
    }

    @Override
    public Stage getStage() {
        return Stage.PHYSICS;
    }

    @Override
    public void update(World mWorld, double fDeltaTime) {
        syncKnownBodies(mWorld);
        mPhysicsWorld.step(fDeltaTime);
        syncTransformsFromBodies(mWorld);
    }

    public PhysicsWorld getPhysicsWorld() {
        return mPhysicsWorld;
    }

    private void syncKnownBodies(World mWorld) {
        Set<Entity> mCurrent = new HashSet<>();

        mWorld.each(PhysicsBodyComponent.class, (mEntity, mComponent) -> {
            mCurrent.add(mEntity);
            if (!mKnownBodies.containsKey(mEntity)) {
                mPhysicsWorld.addBody(mComponent.mBody);
                mKnownBodies.put(mEntity, mComponent.mBody);
            }
        });

        mKnownBodies.entrySet().removeIf(mEntry -> {
            if (mCurrent.contains(mEntry.getKey())) return false;
            mPhysicsWorld.removeBody(mEntry.getValue());
            return true;
        });
    }

    private void syncTransformsFromBodies(World mWorld) {
        mWorld.view(TransformComponent.class, PhysicsBodyComponent.class).forEach(
                (mEntity, mTransform, mPhysicsBody) -> {
                    mTransform.vPosition.set(mPhysicsBody.mBody.getPosition());
                    mTransform.fRotation = mPhysicsBody.mBody.getAngle();
                });
    }
}
