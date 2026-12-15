package ecs.systems;

import core.config.ExplosionSettings;
import core.log.Log;
import core.log.LogCategory;
import ecs.GameSystem;
import ecs.Stage;
import ecs.World;
import ecs.components.CircleColliderComponent;
import ecs.components.MassComponent;
import ecs.components.SleepComponent;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;
import game.Bodies;
import math.Vector2D;
import terrain.TerrainMask;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.IntSupplier;
import java.util.function.ObjIntConsumer;

/**********************************************************************************************
 * Esplosioni (design sez. 5.13): le richieste si accodano e vengono eseguite in POST_UPDATE:
 * cratere, spinta a raggera sui corpi con massa, detriti, effetti. Prima si scava e poi si spinge.
 * Va registrato prima di LifetimeSystem.
 */
public final class ExplosionSystem implements GameSystem {

    /** Esplosione: centro, raggio del cratere e spinta. */
    public record Explosion(double x, double y, double radius, double push) {
    }

    /** Limite della spinta (px/s), molto oltre ogni maxSpeed: valori assurdi non diventano infiniti. */
    private static final double MAX_PUSH_SPEED = 1e6;

    private final TerrainMask mMask;
    private final ExplosionSettings mSettings;
    private final Random mRandom;
    private final IntSupplier mDebrisColor;
    private final ObjIntConsumer<Explosion> mOnExplosion;
    private List<Explosion> mQueue = new ArrayList<>();
    private List<Explosion> mRunning = new ArrayList<>();


    /** @param mOnExplosion effetti: riceve l'esplosione e le celle di terreno rimosse */
    public ExplosionSystem(TerrainMask mMask, ExplosionSettings mSettings, Random mRandom,
                           IntSupplier mDebrisColor, ObjIntConsumer<Explosion> mOnExplosion) {
        this.mMask = mMask;
        this.mSettings = mSettings;
        this.mRandom = mRandom;
        this.mDebrisColor = mDebrisColor;
        this.mOnExplosion = mOnExplosion;
    }

    /** Accoda un'esplosione; false (con WARN) se i valori non sono validi. */
    public boolean explode(double x, double y, double fRadius, double fPush) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(fRadius) || !Double.isFinite(fPush)
                || fRadius <= 0 || fPush < 0) {
            Log.warn(LogCategory.PHYSICS, "Esplosione non valida ignorata: (" + x + ", " + y + ") raggio " + fRadius + " spinta " + fPush);
            return false;
        }
        this.mQueue.add(new Explosion(x, y, fRadius, fPush));
        return true;
    }

    /** Velocita' data a un corpo di massa fMass con il bordo a fDistance dal centro. */
    public static double speedFor(double fDistance, double fBlastRadius, double fPush, double fMass) {
        return fPush * Math.max(0.0, 1.0 - fDistance / fBlastRadius) / fMass;
    }

    @Override
    public Stage getStage() {
        return Stage.POST_UPDATE;
    }

    @Override
    public void update(World mWorld, double fDeltaTime) {
        // Scambio delle liste: le esplosioni accodate durante l'esecuzione vanno allo step dopo.
        List<Explosion> mNow = this.mQueue;
        this.mQueue = this.mRunning;
        this.mRunning = mNow;
        for (Explosion e : mNow) this.run(mWorld, e);
        mNow.clear();
    }

    private void run(World mWorld, Explosion e) {
        int nRemoved = this.mMask.carveCircle(e.x(), e.y(), e.radius());
        int[] mPushed = {0};
        double[] mFastest = {0.0};
        mWorld.view(MassComponent.class, VelocityComponent.class).forEach((mEntity, mMass, mVelocity) -> {
            TransformComponent mTransform = mWorld.getComponent(mEntity, TransformComponent.class);
            if (mTransform == null) return;
            CircleColliderComponent mCollider = mWorld.getComponent(mEntity, CircleColliderComponent.class);
            double fSpeed = this.push(e, mTransform.vPosition, mVelocity.vVelocity, mMass.fMass, mCollider == null ? 0.0 : mCollider.fRadius);
            if (fSpeed <= 0.0) return;
            mPushed[0]++;
            mFastest[0] = Math.max(mFastest[0], fSpeed);
            SleepComponent mSleep = mWorld.getComponent(mEntity, SleepComponent.class);
            if (mSleep == null) return;
            mSleep.bAsleep = false;
            mSleep.nCalmSteps = 0;
        });
        if (nRemoved > 0) this.spawnDebris(mWorld, e);
        this.mOnExplosion.accept(e, nRemoved);
        Log.info(LogCategory.PHYSICS, String.format(Locale.ROOT,
                "Esplosione in (%.0f, %.0f) raggio %.0f: %d celle, %d corpi spinti, velocita' massima %.0f",
                e.x(), e.y(), e.radius(), nRemoved, mPushed[0], mFastest[0]));
    }

    /** Spinge un corpo; ritorna la sua nuova velocita', 0 se fuori portata. */
    private double push(Explosion e, Vector2D vPos, Vector2D vVel, double fMass, double r) {
        double dx = vPos.getX() - e.x(), dy = vPos.getY() - e.y(), fCentre = Math.hypot(dx, dy);
        double fDv = Math.min(MAX_PUSH_SPEED, speedFor(Math.max(0.0, fCentre - r), e.radius() * this.mSettings.blastFactor(), e.push(), fMass));
        if (!(fDv > 0.0)) return 0.0;
        double ux = 0.0, uy = -1.0;
        if (fCentre >= 1e-6) {
            double fX = dx / fCentre, fY = dy / fCentre - this.mSettings.lift(), fLength = Math.hypot(fX, fY);
            if (fLength >= 1e-6) {
                ux = fX / fLength;
                uy = fY / fLength;
            }
        }
        double vx = vVel.getX() + ux * fDv, vy = vVel.getY() + uy * fDv, v = Math.hypot(vx, vy);
        double fScale = v > this.mSettings.maxSpeed() ? this.mSettings.maxSpeed() / v : 1.0;
        vVel.set(vx * fScale, vy * fScale);
        return v * fScale;
    }

    private void spawnDebris(World mWorld, Explosion e) {
        int iColor = this.mDebrisColor.getAsInt();
        Random r = this.mRandom;
        for (int i = 0; i < this.mSettings.debrisCount(); i++) {
            double fPlace = r.nextDouble() * 2.0 * Math.PI, fDistance = Math.sqrt(r.nextDouble()) * e.radius() / 2.0;
            double fAngle = -Math.PI * r.nextDouble(), fSpeed = 200.0 + r.nextDouble() * 400.0;
            Bodies.debris(mWorld, e.x() + Math.cos(fPlace) * fDistance, e.y() + Math.sin(fPlace) * fDistance,
                    Math.cos(fAngle) * fSpeed, Math.sin(fAngle) * fSpeed,
                    2.0 + r.nextDouble(), 4.0 + r.nextDouble() * 2.0, iColor);
        }
    }
}
