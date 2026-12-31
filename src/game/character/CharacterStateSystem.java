package game.character;

import core.config.CharacterSettings;
import core.log.Log;
import core.log.LogCategory;
import ecs.Entity;
import ecs.GameSystem;
import ecs.Stage;
import ecs.World;
import ecs.components.BounceComponent;
import ecs.components.CharacterComponent;
import ecs.components.CharacterComponent.State;
import ecs.components.CircleColliderComponent;
import ecs.components.SleepComponent;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;
import ecs.systems.PhysicsEvents;
import ecs.systems.PhysicsEvents.Impact;
import ecs.systems.PhysicsEvents.Pushed;
import math.Vector2D;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;

/**********************************************************************************************
 * Transizioni di stato dei personaggi, da cio' che la fisica ha fatto nello step: spinte, atterraggi, sonno,
 * terreno che manca. Va registrato dopo ExplosionSystem e prima di LifetimeSystem.
 */
public final class CharacterStateSystem implements GameSystem {

    /** Normale oltre cui il terreno conta come suolo: pendenze fino a circa 45 gradi. */
    private static final double GROUND_NY = -0.7;

    /** Tempo in aria sotto cui l'atterraggio non si ammortizza (s): e' solo un gradino. */
    private static final double MIN_LANDING_TIME = 0.25;

    private final CharacterSettings mSettings;
    private final PhysicsEvents mEvents;
    private final Set<Entity> mPushed = new HashSet<>();
    /** Chi spara: il personaggio di turno; null se nessuno. */
    private final Supplier<Entity> mShooter;
    private final RiseRules mRises;

    /** @param mRises sceglie come ci si rialza */
    public CharacterStateSystem(CharacterSettings mSettings, PhysicsEvents mEvents, Supplier<Entity> mShooter, RiseRules mRises) {
        this.mRises = mRises;
        this.mSettings = mSettings;
        this.mEvents = mEvents;
        this.mShooter = mShooter;
    }

    @Override
    public Stage getStage() {
        return Stage.POST_UPDATE;
    }

    @Override
    public void update(World mWorld, double fDeltaTime) {
        // Prima le spinte: chi tocca terra nello stesso step in cui viene spinto vola via, non atterra.
        this.mPushed.clear();
        for (PhysicsEvents.Event e : this.mEvents.all()) {
            if (e instanceof Pushed p) this.onPushed(mWorld, p);
        }
        for (PhysicsEvents.Event e : this.mEvents.all()) {
            if (!(e instanceof Impact i) || this.mPushed.contains(i.entity())) continue;
            CharacterComponent c = character(mWorld, i.entity());
            if (c == null) continue;
            if (c.state == State.AIRBORNE && i.ny() < GROUND_NY) {
                stop(mWorld, i.entity(), c);
            }
        }
        mWorld.view(CharacterComponent.class, SleepComponent.class).forEach((mEntity, c, mSleep) -> {
            // Chi e' morto resta com'e' alla fine di un volo: disteso, senza rialzarsi.
            if (c.bDead) {
                if (c.state != State.BLOWN) this.collapse(c);
            } else if (mSleep.bAsleep && c.state != State.GROUNDED) {
                land(mWorld, mEntity, c);
            } else if (!mSleep.bAsleep && c.state == State.GROUNDED) {
                c.enter(State.AIRBORNE);
            }
            Vector2D v = mWorld.getComponent(mEntity, VelocityComponent.class).vVelocity;
            CircleColliderComponent mCollider = mWorld.getComponent(mEntity, CircleColliderComponent.class);
            Tumble.update(c, v.getX(), v.getY(), mCollider.bContact, mCollider.fNormalX, mCollider.fNormalY,
                    this.mRises::choose, fDeltaTime);
            LimbInertia.update(c, v.getX(), v.getY(), this.mRises.animations(), fDeltaTime);
            lookBack(c, mWorld.getComponent(mEntity, TransformComponent.class).vPosition.getX());
        });
    }

    private void onPushed(World mWorld, Pushed p) {
        CharacterComponent c = character(mWorld, p.entity());
        if (c == null) return;
        this.mPushed.add(p.entity());
        if (p.speed() >= this.mSettings.blownSpeed()) {
            LimbInertia.start(c, c.state == State.BLOWN, this.mRises.animations());
            c.enter(State.BLOWN);
            c.hitKind = p.kind();
            double vx = mWorld.getComponent(p.entity(), VelocityComponent.class).vVelocity.getX();
            Tumble.start(c, vx);
            mWorld.getComponent(p.entity(), BounceComponent.class).fBounciness = this.mSettings.blownBounce();
            c.fLookX = this.shooterX(mWorld, p);
            Log.info(LogCategory.CHAR, String.format(Locale.ROOT, "%s vola via (spinta %.0f px/s)", c.mSheet.name(), p.speed()));
        } else if (c.state == State.GROUNDED) {
            c.enter(State.AIRBORNE);
        }
    }

    /** Si accascia, anche se nessuna spinta lo ha sbalzato. */
    private void collapse(CharacterComponent c) {
        LimbInertia.start(c, false, this.mRises.animations());
        c.enter(State.BLOWN);
        Tumble.start(c, 0);
    }

    /** Dove guardera' rialzandosi: chi ha sparato; se ha colpito se stesso o non c'e', il punto dell'esplosione. */
    private double shooterX(World mWorld, Pushed p) {
        Entity mShooter = this.mShooter.get();
        if (mShooter == null || mShooter.equals(p.entity())) return p.fromX();
        TransformComponent t = mWorld.getComponent(mShooter, TransformComponent.class);
        return t == null ? p.fromX() : t.vPosition.getX();
    }

    /** Finito il volo si gira verso chi ha sparato: se si rialza, quando lo dice l'animazione (voltati). */
    private static void lookBack(CharacterComponent c, double x) {
        if (Double.isNaN(c.fLookX) || c.state != State.GROUNDED || (c.bRising && c.fRise < c.mRise.turnAroundAt())) return;
        if (Math.abs(c.fLookX - x) > 1) c.nFacing = c.fLookX > x ? 1 : -1;
        c.fLookX = Double.NaN;
    }

    /** Salto o caduta che tocca il suolo: si ferma subito, senza scivolare. Chi e' sbalzato invece rotola. */
    private static void stop(World mWorld, Entity mEntity, CharacterComponent c) {
        mWorld.getComponent(mEntity, VelocityComponent.class).vVelocity.set(0, 0);
        mWorld.getComponent(mEntity, SleepComponent.class).bAsleep = true;
        land(mWorld, mEntity, c);
    }

    private static void land(World mWorld, Entity mEntity, CharacterComponent c) {
        if (c.state == State.BLOWN) {
            Log.info(LogCategory.CHAR, String.format(Locale.ROOT, "%s si ferma dopo un volo di %.1f s", c.mSheet.name(), c.fStateTime));
        }
        boolean bLanding = c.state == State.AIRBORNE && c.fStateTime > MIN_LANDING_TIME;
        c.enter(State.GROUNDED);
        c.bLanding = bLanding;
        mWorld.getComponent(mEntity, BounceComponent.class).fBounciness = 0.0;
    }

    private static CharacterComponent character(World mWorld, Entity mEntity) {
        return mWorld.isAlive(mEntity) ? mWorld.getComponent(mEntity, CharacterComponent.class) : null;
    }
}
