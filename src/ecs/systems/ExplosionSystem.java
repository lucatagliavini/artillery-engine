package ecs.systems;

import core.config.ExplosionSettings;
import core.log.Log;
import core.log.LogCategory;
import ecs.GameSystem;
import ecs.Stage;
import ecs.World;
import ecs.components.HitKind;
import ecs.components.CircleColliderComponent;
import ecs.components.MassComponent;
import ecs.components.SleepComponent;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;
import game.Bodies;
import game.damage.Blow;
import math.Vector2D;
import terrain.TerrainMask;

import java.util.ArrayList;
import java.util.Collections;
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

    /** Animazione delle esplosioni senza uno stile proprio. */
    public static final String DEFAULT_STYLE = "standard";

    /**
     * Esplosione: centro, raggio del cratere, spinta (0 = solo un buco) e detriti se scava.
     * @param style animazione in weapons/esplosioni/; vuoto = nessuna
     * @param blow da dove viene il danno; null = nessun danno
     */
    public record Explosion(double x, double y, double radius, double push, int debris, String style, Blow blow) {
    }

    /** Limite della spinta (px/s), molto oltre ogni maxSpeed: valori assurdi non diventano infiniti. */
    private static final double MAX_PUSH_SPEED = 1e6;

    private final TerrainMask mMask;
    private final ExplosionSettings mSettings;
    private final Random mRandom;
    private final IntSupplier mDebrisColor;
    private final ObjIntConsumer<Explosion> mOnExplosion;
    private final PhysicsEvents mEvents;
    private List<Explosion> mQueue = new ArrayList<>();
    private List<Explosion> mRunning = new ArrayList<>();


    /** @param mOnExplosion effetti: riceve l'esplosione e le celle di terreno rimosse */
    public ExplosionSystem(TerrainMask mMask, ExplosionSettings mSettings, Random mRandom,
                           IntSupplier mDebrisColor, ObjIntConsumer<Explosion> mOnExplosion, PhysicsEvents mEvents) {
        this.mMask = mMask;
        this.mSettings = mSettings;
        this.mRandom = mRandom;
        this.mDebrisColor = mDebrisColor;
        this.mOnExplosion = mOnExplosion;
        this.mEvents = mEvents;
    }

    /** Velocita' massima di un corpo spinto (px/s). */
    public double maxSpeed() {
        return this.mSettings.maxSpeed();
    }

    /** Accoda un'esplosione; false (con WARN) se i valori non sono validi. */
    public boolean explode(double x, double y, double fRadius, double fPush) {
        return this.explode(x, y, fRadius, fPush, DEFAULT_STYLE);
    }

    /** Come sopra, con l'animazione data. */
    public boolean explode(double x, double y, double fRadius, double fPush, String mStyle) {
        return this.explode(x, y, fRadius, fPush, mStyle, null);
    }

    /** Come sopra, con il danno. */
    public boolean explode(double x, double y, double fRadius, double fPush, String mStyle, Blow b) {
        return this.enqueue(x, y, fRadius, fPush, this.mSettings.debrisCount(), mStyle, b);
    }

    /** Esplosioni eseguite nell'ultimo step, in ordine (sola lettura). */
    public List<Explosion> executed() {
        return Collections.unmodifiableList(this.mRunning);
    }

    /** Solo un buco, con pochi detriti: niente spinta ne' animazione. */
    public boolean hole(double x, double y, double fRadius, int nDebris) {
        return this.enqueue(x, y, fRadius, 0, nDebris, "", null);
    }

    private boolean enqueue(double x, double y, double fRadius, double fPush, int nDebris, String mStyle, Blow b) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(fRadius) || !Double.isFinite(fPush)
                || fRadius <= 0 || fPush < 0) {
            Log.warn(LogCategory.PHYSICS, "Esplosione non valida ignorata: (" + x + ", " + y + ") raggio " + fRadius + " spinta " + fPush);
            return false;
        }
        this.mQueue.add(new Explosion(x, y, fRadius, fPush, nDebris, mStyle, b));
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
        this.mRunning.clear();
        this.mQueue = this.mRunning;
        this.mRunning = mNow;
        for (Explosion e : mNow) this.run(mWorld, e);
    }

    private void run(World mWorld, Explosion e) {
        int nRemoved = this.mMask.carveCircle(e.x(), e.y(), e.radius());
        int[] mPushed = {0};
        double[] mFastest = {0.0};
        mWorld.view(MassComponent.class, VelocityComponent.class).forEach((mEntity, mMass, mVelocity) -> {
            TransformComponent mTransform = mWorld.getComponent(mEntity, TransformComponent.class);
            if (mTransform == null) return;
            CircleColliderComponent mCollider = mWorld.getComponent(mEntity, CircleColliderComponent.class);
            double fDv = this.pushSpeed(e, mTransform.vPosition, mMass.fMass, mCollider == null ? 0.0 : mCollider.fRadius);
            if (!(fDv > 0.0)) return;
            double fSpeed = this.push(e, mTransform.vPosition, mVelocity.vVelocity, fDv);
            this.mEvents.add(new PhysicsEvents.Pushed(mEntity, fDv, e.x(), e.y(), HitKind.ESPLOSIONE));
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

    /** Velocita' che l'esplosione da' a un corpo di raggio r; 0 se fuori portata. */
    private double pushSpeed(Explosion e, Vector2D vPos, double fMass, double r) {
        double fCentre = Math.hypot(vPos.getX() - e.x(), vPos.getY() - e.y());
        return Math.min(MAX_PUSH_SPEED, speedFor(Math.max(0.0, fCentre - r), e.radius() * this.mSettings.blastFactor(), e.push(), fMass));
    }

    /** Aggiunge la spinta fDv alla velocita' del corpo; ritorna la sua nuova velocita'. */
    private double push(Explosion e, Vector2D vPos, Vector2D vVel, double fDv) {
        double dx = vPos.getX() - e.x(), dy = vPos.getY() - e.y(), fCentre = Math.hypot(dx, dy);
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
        for (int i = 0; i < e.debris(); i++) {
            double fPlace = r.nextDouble() * 2.0 * Math.PI, fDistance = Math.sqrt(r.nextDouble()) * e.radius() / 2.0;
            double fAngle = -Math.PI * r.nextDouble(), fSpeed = 200.0 + r.nextDouble() * 400.0;
            Bodies.debris(mWorld, e.x() + Math.cos(fPlace) * fDistance, e.y() + Math.sin(fPlace) * fDistance,
                    Math.cos(fAngle) * fSpeed, Math.sin(fAngle) * fSpeed,
                    2.0 + r.nextDouble(), 4.0 + r.nextDouble() * 2.0, iColor);
        }
    }
}
