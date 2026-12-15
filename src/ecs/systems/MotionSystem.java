package ecs.systems;

import core.config.PhysicsSettings;
import ecs.GameSystem;
import ecs.Stage;
import ecs.World;
import ecs.components.GravityComponent;
import ecs.components.SleepComponent;
import ecs.components.VelocityComponent;
import ecs.components.WindAffectedComponent;

import java.util.function.DoubleSupplier;

/** Applica gravita' e vento alle velocita'. La posizione la aggiorna TerrainCollisionSystem. */
public final class MotionSystem implements GameSystem {

    private final PhysicsSettings mSettings;
    private final DoubleSupplier mWind;


    public MotionSystem(PhysicsSettings mSettings, DoubleSupplier mWind) {
        this.mSettings = mSettings;
        this.mWind = mWind;
    }

    @Override
    public Stage getStage() {
        return Stage.PHYSICS;
    }

    @Override
    public void update(World mWorld, double fDeltaTime) {
        double fGravity = this.mSettings.gravity() * fDeltaTime;
        double fWind = this.mWind.getAsDouble() * this.mSettings.windAcceleration() * fDeltaTime;
        mWorld.each(VelocityComponent.class, (mEntity, mVelocity) -> {
            SleepComponent mSleep = mWorld.getComponent(mEntity, SleepComponent.class);
            if (mSleep != null && mSleep.bAsleep) return;
            GravityComponent mGravity = mWorld.getComponent(mEntity, GravityComponent.class);
            WindAffectedComponent mAffected = mWorld.getComponent(mEntity, WindAffectedComponent.class);
            mVelocity.vVelocity.set(
                    mVelocity.vVelocity.getX() + (mAffected == null ? 0.0 : fWind * mAffected.fFactor),
                    mVelocity.vVelocity.getY() + (mGravity == null ? 0.0 : fGravity * mGravity.fScale));
        });
    }
}
