package ecs.systems;

import core.config.DamageRules.Zone;
import ecs.Entity;
import ecs.GameSystem;
import ecs.Stage;
import ecs.World;
import ecs.components.HitKind;
import ecs.components.SleepComponent;
import ecs.components.VelocityComponent;
import game.damage.Blow;
import math.Vector2D;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**********************************************************************************************
 * Cio' che e' successo ai corpi nell'ultimo step, per le regole di gioco (design sez. 5.5): la fisica
 * scrive, chi serve legge in POST_UPDATE o dopo World.update. La lista si svuota all'inizio dello step seguente.
 */
public final class PhysicsEvents implements GameSystem {

    public sealed interface Event permits Impact, Pushed, Struck, Hurt, Removed {
        Entity entity();
    }

    /**
     * Corpo che tocca il terreno: all'inizio di ogni contatto, anche lento, e a ogni rimbalzo. Al massimo uno
     * per corpo e per step, il piu' violento.
     * @param x punto di contatto
     * @param y punto di contatto
     * @param nx normale unitaria, dal terreno verso il corpo
     * @param ny come nx
     * @param speed velocita' contro il terreno (px/s)
     */
    public record Impact(Entity entity, double x, double y, double nx, double ny, double speed) implements Event {
    }

    /**
     * Corpo spinto da un'esplosione (uno per esplosione) o da un colpo diretto.
     * @param speed velocita' data dalla spinta (px/s), non quella totale del corpo
     * @param fromX centro dell'esplosione, con fromY
     * @param kind che colpo era
     */
    public record Pushed(Entity entity, double speed, double fromX, double fromY, HitKind kind) implements Event {
    }

    /**
     * Personaggio centrato da un colpo diretto, che voli via o no: serve agli effetti.
     * @param x punto colpito, con y
     * @param dirX verso del colpo (unitario), con dirY
     * @param blow da dove viene il danno; null = nessun danno
     */
    public record Struck(Entity entity, double x, double y, double dirX, double dirY, Blow blow) implements Event {
    }

    /**
     * Personaggio che ha perso vita.
     * @param x cima della figura, con y
     * @param amount vita tolta davvero
     * @param zone zona centrata; null se era solo vicino a un'esplosione
     * @param team squadra che ha sparato; -1 = nessuna
     */
    public record Hurt(Entity entity, double x, double y, int amount, Zone zone, int team) implements Event {
    }

    /** Corpo tolto dal mondo dalla fisica; l'entity e' gia' distrutta, resta valida come identita'. */
    public record Removed(Entity entity, double x, double y, Cause cause) implements Event {
    }

    public enum Cause {
        /** Rimasto nel liquido per water.sinkTime. */
        SUNK,
        /** Caduto sotto la mappa, o creato oltre i bordi. */
        OUT_OF_MAP,
        /** Posizione, velocita' o raggio non validi. */
        INVALID
    }

    private final List<Event> mEvents = new ArrayList<>();


    void add(Event e) {
        this.mEvents.add(e);
    }

    /**
     * Spinge un corpo con un colpo che non e' un'esplosione: lo sveglia, ne cambia la velocita' di (dvx, dvy) e lo segnala.
     * @param fromX da dove arriva il colpo, con fromY
     * @param fMaxSpeed velocita' massima del corpo dopo la spinta (px/s)
     */
    public void push(World w, Entity e, double dvx, double dvy, double fromX, double fromY, double fMaxSpeed, HitKind kind) {
        Vector2D v = w.getComponent(e, VelocityComponent.class).vVelocity;
        double vx = v.getX() + dvx, vy = v.getY() + dvy, fSpeed = Math.hypot(vx, vy);
        double fScale = fSpeed > fMaxSpeed ? fMaxSpeed / fSpeed : 1.0;
        v.set(vx * fScale, vy * fScale);
        SleepComponent mSleep = w.getComponent(e, SleepComponent.class);
        if (mSleep != null) {
            mSleep.bAsleep = false;
            mSleep.nCalmSteps = 0;
        }
        this.add(new Pushed(e, Math.hypot(dvx, dvy), fromX, fromY, kind));
    }

    /** Segnala che un colpo diretto ha centrato e in (x, y), arrivando nel verso (dirX, dirY). */
    public void struck(Entity e, double x, double y, double dirX, double dirY, Blow b) {
        this.add(new Struck(e, x, y, dirX, dirY, b));
    }

    /** Segnala che e ha perso vita (vedi Hurt). */
    public void hurt(Entity e, double x, double y, int nAmount, Zone z, int nTeam) {
        this.add(new Hurt(e, x, y, nAmount, z, nTeam));
    }

    /** Eventi dell'ultimo step, in ordine (sola lettura). */
    public List<Event> all() {
        return Collections.unmodifiableList(this.mEvents);
    }

    @Override
    public Stage getStage() {
        return Stage.PRE_UPDATE;
    }

    @Override
    public void update(World mWorld, double fDeltaTime) {
        this.mEvents.clear();
    }
}
