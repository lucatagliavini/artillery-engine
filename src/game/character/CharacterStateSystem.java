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
import ecs.components.SleepComponent;
import ecs.components.VelocityComponent;
import ecs.systems.PhysicsEvents;
import ecs.systems.PhysicsEvents.Impact;
import ecs.systems.PhysicsEvents.Pushed;
import game.Bodies;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**********************************************************************************************
 * Transizioni di stato dei personaggi, da cio' che la fisica ha fatto nello step: spinte, atterraggi, sonno,
 * terreno che manca. Va registrato dopo ExplosionSystem e prima di LifetimeSystem.
 */
public final class CharacterStateSystem implements GameSystem {

    /** Normale oltre cui il terreno conta come suolo: pendenze fino a circa 45 gradi. */
    private static final double GROUND_NY = -0.7;

    /** Tempo in aria sotto cui l'atterraggio non si ammortizza (s): e' solo un gradino. */
    private static final double MIN_LANDING_TIME = 0.25;

    /** Velocita' oltre cui chi e' sbalzato e' del tutto inclinato (px/s): rallentando torna in piedi. */
    private static final double SWIM_SPEED = 220.0;
    /** Tempi per inclinarsi e per rimettersi in piedi (s). */
    private static final double SWIM_IN = 0.12, SWIM_OUT = 0.35;

    private final CharacterSettings mSettings;
    private final PhysicsEvents mEvents;
    private final Set<Entity> mPushed = new HashSet<>();


    public CharacterStateSystem(CharacterSettings mSettings, PhysicsEvents mEvents) {
        this.mSettings = mSettings;
        this.mEvents = mEvents;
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
            if (e instanceof Impact i && i.ny() < GROUND_NY && !this.mPushed.contains(i.entity())) onImpact(mWorld, i);
        }
        mWorld.view(CharacterComponent.class, SleepComponent.class).forEach((mEntity, c, mSleep) -> {
            if (mSleep.bAsleep && c.state != State.GROUNDED) {
                land(mWorld, mEntity, c);
            } else if (!mSleep.bAsleep && c.state == State.GROUNDED) {
                c.enter(State.AIRBORNE);
            }
            updateSwim(c, mWorld.getComponent(mEntity, VelocityComponent.class).vVelocity.length(), fDeltaTime);
        });
    }

    private static void updateSwim(CharacterComponent c, double fSpeed, double fDt) {
        double fTarget = c.state == State.BLOWN ? Math.min(1.0, fSpeed / SWIM_SPEED) : 0.0;
        c.fSwim = fTarget > c.fSwim ? Math.min(fTarget, c.fSwim + fDt / SWIM_IN) : Math.max(fTarget, c.fSwim - fDt / SWIM_OUT);
    }

    private void onPushed(World mWorld, Pushed p) {
        CharacterComponent c = character(mWorld, p.entity());
        if (c == null) return;
        this.mPushed.add(p.entity());
        if (p.speed() >= this.mSettings.blownSpeed()) {
            c.enter(State.BLOWN);
            // Vola a testa avanti: guarda dove sta andando.
            double vx = mWorld.getComponent(p.entity(), VelocityComponent.class).vVelocity.getX();
            if (vx != 0) c.nFacing = vx > 0 ? 1 : -1;
            mWorld.getComponent(p.entity(), BounceComponent.class).fBounciness = Bodies.BLOWN_BOUNCE;
            Log.info(LogCategory.CHAR, String.format(Locale.ROOT, "%s vola via (spinta %.0f px/s)", c.mSheet.name(), p.speed()));
        } else if (c.state == State.GROUNDED) {
            c.enter(State.AIRBORNE);
        }
    }

    /** Salto o caduta che tocca il suolo: si ferma subito, senza scivolare. Chi e' sbalzato invece rotola. */
    private static void onImpact(World mWorld, Impact i) {
        CharacterComponent c = character(mWorld, i.entity());
        if (c == null || c.state != State.AIRBORNE) return;
        mWorld.getComponent(i.entity(), VelocityComponent.class).vVelocity.set(0, 0);
        mWorld.getComponent(i.entity(), SleepComponent.class).bAsleep = true;
        land(mWorld, i.entity(), c);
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
