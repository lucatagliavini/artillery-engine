package game.character;

import core.config.CharacterSettings;
import core.config.CharacterSheet;
import core.log.Log;
import core.log.LogCategory;
import ecs.Entity;
import ecs.GameSystem;
import ecs.Stage;
import ecs.World;
import ecs.components.CharacterComponent;
import ecs.components.CharacterComponent.State;
import ecs.components.CircleColliderComponent;
import ecs.components.SleepComponent;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;
import game.Bodies;
import math.Vector2D;
import terrain.TerrainMask;

import java.util.function.Function;

/**********************************************************************************************
 * Esegue i comandi dei personaggi (design sez. 5.6). A terra il corpo e' addormentato e lo sposta Walker;
 * salto e caduta lo svegliano e da li' decide la fisica: in aria i comandi muovono solo la mira.
 */
public final class CharacterControllerSystem implements GameSystem {

    /** Altezza delle spalle rispetto a quella della figura. */
    private static final double SHOULDERS = 21.0 / 36.0;

    /** Inclinazione entro cui chi si rialza puo' gia' muoversi (gradi). */
    private static final double STANDING_TILT = 20.0;

    private final TerrainMask mMask;
    private final CharacterSettings mSettings;
    private final Function<Entity, CharacterCommand> mCommands;


    /** @param mCommands comando di ogni personaggio, CharacterCommand.NONE per chi non ne ha */
    public CharacterControllerSystem(TerrainMask mMask, CharacterSettings mSettings, Function<Entity, CharacterCommand> mCommands) {
        this.mMask = mMask;
        this.mSettings = mSettings;
        this.mCommands = mCommands;
    }

    /** La mira parte dalle spalle: quanto stanno sopra il centro del cerchio (px). */
    public static double aimHeight(CharacterSettings mSettings) {
        return mSettings.height() * SHOULDERS - Bodies.CHARACTER_RADIUS;
    }

    @Override
    public Stage getStage() {
        return Stage.UPDATE;
    }

    @Override
    public void update(World mWorld, double fDeltaTime) {
        mWorld.view(CharacterComponent.class, TransformComponent.class).forEach((mEntity, c, mTransform) -> {
            CharacterCommand mCommand = this.mCommands.apply(mEntity);
            c.fStateTime += fDeltaTime;
            if (c.state == State.GROUNDED) this.move(mWorld, mEntity, c, mTransform.vPosition, mCommand, fDeltaTime);
            this.aim(c, mTransform.vPosition, mCommand, fDeltaTime);
        });
    }

    private void move(World mWorld, Entity mEntity, CharacterComponent c, Vector2D vPos, CharacterCommand mCommand, double fDt) {
        c.bWalking = false;
        // Si sta ancora rialzando dopo un volo.
        if (Math.abs(c.fTilt) > STANDING_TILT) return;
        if (c.fWindup > 0) {
            this.windUp(mWorld, mEntity, c, fDt);
            return;
        }
        c.bCrouched = mCommand.crouch();
        int nDir = c.bCrouched ? 0 : Integer.signum(mCommand.walk());
        if (nDir != 0) {
            c.nFacing = nDir;
        } else if (Double.isFinite(mCommand.aimX()) && mCommand.aimX() != vPos.getX()) {
            c.nFacing = mCommand.aimX() > vPos.getX() ? 1 : -1;
        }
        if (c.bCrouched) return;
        if (mCommand.jump()) {
            this.windUp(mWorld, mEntity, c, fDt);
            return;
        }
        double fSpeed = this.scaled(this.mSettings.walkSpeed(), c.mSheet.pace()), fDistance = fSpeed * fDt;
        if (nDir == 0 || fDistance <= 0.0) return;
        double r = mWorld.getComponent(mEntity, CircleColliderComponent.class).fRadius;
        Walker.Result mResult = Walker.step(this.mMask, vPos, r, nDir, fDistance, this.mSettings.maxStep());
        if (mResult == Walker.Result.BLOCKED) return;
        c.fWalked += fDistance;
        c.bWalking = true;
        if (mResult == Walker.Result.FALLING) launch(mWorld, mEntity, c, nDir * fSpeed, 0.0);
    }

    /** Si accuccia e, a caricamento finito, stacca da terra. */
    private void windUp(World mWorld, Entity mEntity, CharacterComponent c, double fDt) {
        c.fWindup = this.mSettings.jumpWindup() <= 0 ? 1.0 : c.fWindup + fDt / this.mSettings.jumpWindup();
        if (c.fWindup < 1.0) return;
        double vx = this.scaled(this.mSettings.jumpSpeedX(), c.mSheet.jump()), vy = this.scaled(this.mSettings.jumpSpeedY(), c.mSheet.jump());
        launch(mWorld, mEntity, c, c.nFacing * vx, -vy);
        c.bJumped = true;
        Log.info(LogCategory.CHAR, c.mSheet.name() + " salta");
    }

    /** Affida il corpo alla fisica con la velocita' data. */
    private static void launch(World mWorld, Entity mEntity, CharacterComponent c, double vx, double vy) {
        mWorld.getComponent(mEntity, VelocityComponent.class).vVelocity.set(vx, vy);
        SleepComponent mSleep = mWorld.getComponent(mEntity, SleepComponent.class);
        mSleep.bAsleep = false;
        mSleep.nCalmSteps = 0;
        c.enter(State.AIRBORNE);
    }

    private void aim(CharacterComponent c, Vector2D vPos, CharacterCommand mCommand, double fDt) {
        if (Double.isFinite(mCommand.aimX()) && Double.isFinite(mCommand.aimY())) {
            c.fAimBase = Math.atan2(mCommand.aimY() - (vPos.getY() - aimHeight(this.mSettings)), mCommand.aimX() - vPos.getX());
        }
        c.fSwayTime = (c.fSwayTime + fDt) % this.mSettings.swayPeriod();
        double fSway = c.bCrouched ? this.mSettings.crouchSway() : this.mSettings.sway();
        // Mano ferma: piu' e' alta, meno oscilla.
        double fAmplitude = Math.toRadians(fSway) * (1.0 - this.mSettings.statStep() * (c.mSheet.steady() - 3));
        c.fAim = c.fAimBase + fAmplitude * Math.sin(2.0 * Math.PI * c.fSwayTime / this.mSettings.swayPeriod());
    }

    private double scaled(double fBase, int nStat) {
        return CharacterSheet.scaled(fBase, nStat, this.mSettings.statStep());
    }
}
