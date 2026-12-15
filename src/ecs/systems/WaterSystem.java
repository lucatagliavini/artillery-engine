package ecs.systems;

import core.config.PhysicsSettings;
import core.config.WaterSettings;
import core.log.Log;
import core.log.LogCategory;
import ecs.Entity;
import ecs.GameSystem;
import ecs.Stage;
import ecs.World;
import ecs.components.CircleColliderComponent;
import ecs.components.MassComponent;
import ecs.components.SleepComponent;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;
import ecs.components.WaterBodyComponent;
import effects.ParticleSystem;
import effects.ParticleSystem.Kind;
import math.Vector2D;
import terrain.TerrainMask;
import water.Splashes;
import water.WaterSurface;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**********************************************************************************************
 * Corpi nel liquido: splash all'ingresso, attrito e galleggiamento, bolle, rimozione dopo
 * sinkTime. Avanza poi superficie e particelle. Va registrato dopo TerrainCollisionSystem.
 */
public final class WaterSystem implements GameSystem {

    private final WaterSurface mWater;
    private final ParticleSystem mParticles;
    private final TerrainMask mMask;
    private final WaterSettings mSettings;
    private final PhysicsSettings mPhysics;
    private final PhysicsEvents mEvents;
    private final List<Entity> mSunk = new ArrayList<>();
    private int nSplashes = 0;


    public WaterSystem(WaterSurface mWater, ParticleSystem mParticles, TerrainMask mMask,
                       WaterSettings mSettings, PhysicsSettings mPhysics, PhysicsEvents mEvents) {
        this.mWater = mWater;
        this.mParticles = mParticles;
        this.mMask = mMask;
        this.mSettings = mSettings;
        this.mPhysics = mPhysics;
        this.mEvents = mEvents;
    }

    @Override
    public Stage getStage() {
        return Stage.PHYSICS;
    }

    @Override
    public void update(World mWorld, double fDeltaTime) {
        mWorld.view(WaterBodyComponent.class, VelocityComponent.class).forEach((mEntity, mBody, mVelocity) -> {
            TransformComponent mTransform = mWorld.getComponent(mEntity, TransformComponent.class);
            if (mTransform != null) this.step(mWorld, mEntity, mBody, mTransform.vPosition, mVelocity.vVelocity, fDeltaTime);
        });
        this.mSunk.forEach(mWorld::destroyEntity);
        this.mSunk.clear();
        this.mWater.step(fDeltaTime);
        this.mParticles.step(fDeltaTime, this.mWater, this.mMask, this.mSettings.dropGravity());
    }

    private void step(World mWorld, Entity mEntity, WaterBodyComponent mBody, Vector2D vPos, Vector2D vVel, double fDt) {
        CircleColliderComponent mCollider = mWorld.getComponent(mEntity, CircleColliderComponent.class);
        double r = mCollider == null ? 0.0 : mCollider.fRadius;
        boolean bUnder = this.mWater.isUnderwater(vPos.getX(), vPos.getY());
        if (bUnder && !mBody.bSubmerged && vVel.getY() > 0) {
            MassComponent mMass = mWorld.getComponent(mEntity, MassComponent.class);
            Splashes.splash(this.mWater, this.mParticles, vPos.getX(), vVel.getY(), mMass == null ? 1.0 : mMass.fMass, r);
            this.nSplashes++;
            Log.debug(LogCategory.WATER, "Corpo in acqua: " + mEntity);
        }
        mBody.bSubmerged = bUnder;
        // Chi sta sopra il livello a riposo e' solo bagnato dalle onde: non sta affondando.
        boolean bAboveRest = vPos.getY() <= this.mWater.restY();
        if (bAboveRest) mBody.fTimeUnderwater = 0.0;
        if (!bUnder) return;

        SleepComponent mSleep = mWorld.getComponent(mEntity, SleepComponent.class);
        if (mSleep == null || !mSleep.bAsleep) {
            double fKeep = Math.exp(-this.mSettings.drag() * fDt);
            vVel.set(vVel.getX() * fKeep,
                    vVel.getY() * fKeep - this.mPhysics.gravity() * this.mSettings.buoyancy() * fDt);
        }
        mBody.fBubbleAccumulator += this.mSettings.sinkBubblesPerSecond() * fDt;
        Random mRandom = this.mParticles.random();
        for (; mBody.fBubbleAccumulator >= 1.0; mBody.fBubbleAccumulator--) {
            this.mParticles.emit(Kind.BUBBLE, vPos.getX() + (mRandom.nextDouble() * 2.0 - 1.0) * r, vPos.getY() - r,
                    0, 0, 1.2 + mRandom.nextDouble() * 1.8);
        }
        if (!bAboveRest) mBody.fTimeUnderwater += fDt;
        if (mBody.fTimeUnderwater >= this.mSettings.sinkTime()) {
            Log.debug(LogCategory.WATER, "Affondato: " + mEntity);
            this.mSunk.add(mEntity);
            this.mEvents.add(new PhysicsEvents.Removed(mEntity, vPos.getX(), vPos.getY(), PhysicsEvents.Cause.SUNK));
        }
    }

    /** Splash generati dai corpi dall'avvio. */
    public int splashCount() {
        return this.nSplashes;
    }
}
