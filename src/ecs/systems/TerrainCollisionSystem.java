package ecs.systems;

import core.config.PhysicsSettings;
import core.log.Log;
import core.log.LogCategory;
import ecs.Entity;
import ecs.GameSystem;
import ecs.Stage;
import ecs.World;
import ecs.components.BounceComponent;
import ecs.components.CircleColliderComponent;
import ecs.components.SleepComponent;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;
import math.Vector2D;
import terrain.TerrainMask;
import terrain.TerrainQuery;
import terrain.TerrainQuery.Contact;

import java.util.ArrayList;
import java.util.List;

/**********************************************************************************************
 * Muove i corpi circolari contro la maschera (design sez. 5.5): sotto-passi lunghi al massimo
 * mezzo raggio, ventaglio di raggi verso la velocita' per trovare l'urto, normale misurata
 * tutto attorno, rimbalzo e attrito. Dopo un urto il corpo
 * prosegue con la nuova velocita' per il tempo rimasto dello step. Corpi non validi o usciti
 * sotto la mappa vengono rimossi; quelli fermi si addormentano finche' il terreno li regge.
 */
public final class TerrainCollisionSystem implements GameSystem {

    /** Iterazioni oltre i sotto-passi, per consumare il tempo rimasto dopo gli urti. */
    private static final int EXTRA_ITERATIONS = 4;
    private static final int MAX_EXPEL = 4;
    private static final double SKIN = 0.01;
    /** Distanza oltre il raggio entro cui il terreno conta per la normale di contatto (px). */
    private static final double CONTACT_RANGE = 1.0;
    /** Spostamento entro cui un corpo che trema conta come fermo (px). */
    private static final double STILL_RANGE = 2.0;

    private final TerrainMask mMask;
    private final PhysicsSettings mSettings;
    private final List<Entity> mRemoved = new ArrayList<>();


    public TerrainCollisionSystem(TerrainMask mMask, PhysicsSettings mSettings) {
        this.mMask = mMask;
        this.mSettings = mSettings;
    }

    @Override
    public Stage getStage() {
        return Stage.PHYSICS;
    }

    @Override
    public void update(World mWorld, double fDeltaTime) {
        mWorld.view(VelocityComponent.class, CircleColliderComponent.class).forEach((mEntity, mVelocity, mCollider) -> {
            TransformComponent mTransform = mWorld.getComponent(mEntity, TransformComponent.class);
            if (mTransform == null) return;
            SleepComponent mSleep = mWorld.getComponent(mEntity, SleepComponent.class);
            if (mSleep != null && mSleep.bAsleep && !this.wakes(mEntity, mTransform.vPosition, mCollider.fRadius, mSleep)) return;
            if (!this.step(mEntity, mTransform.vPosition, mVelocity.vVelocity, mCollider.fRadius,
                    mWorld.getComponent(mEntity, BounceComponent.class), mSleep, fDeltaTime)) {
                this.mRemoved.add(mEntity);
            }
        });
        this.mRemoved.forEach(mWorld::destroyEntity);
        this.mRemoved.clear();
    }

    /** Avanza un corpo di uno step; false se va rimosso. */
    private boolean step(Entity mEntity, Vector2D vPos, Vector2D vVel, double r, BounceComponent mBounce,
                         SleepComponent mSleep, double fDt) {
        double fSpeed = vVel.length();
        if (!Double.isFinite(vPos.getX()) || !Double.isFinite(vPos.getY()) || !Double.isFinite(fSpeed)
                || !Double.isFinite(r) || r <= 0) {
            Log.warn(LogCategory.PHYSICS, "Corpo non valido rimosso: " + mEntity + " pos=(" + vPos.getX() + ", " + vPos.getY()
                    + ") vel=(" + vVel.getX() + ", " + vVel.getY() + ") raggio=" + r);
            return false;
        }
        if (vPos.getY() - r > this.mMask.height()) {
            Log.debug(LogCategory.PHYSICS, "Corpo uscito sotto la mappa: " + mEntity);
            return false;
        }
        double fBounciness = mBounce == null ? 0.0 : mBounce.fBounciness;
        double fFriction = mBounce == null ? 0.0 : mBounce.fFriction * this.mSettings.friction();

        double fWanted = Math.max(1.0, Math.ceil(fSpeed * fDt / (r / 2.0)));
        int n = (int) Math.min(fWanted, this.mSettings.maxSubsteps());
        if (fWanted > n) {
            Log.debug(LogCategory.PHYSICS, "Sotto-passi limitati a " + n + " (richiesti " + fWanted + ") per " + mEntity);
        }
        // Oltre il limite il corpo percorre meno strada del dovuto, ma mai piu' di mezzo raggio per sotto-passo.
        double fSlice = fDt / n, fLeft = fDt, fMaxMove = r / 2.0;
        boolean bContact = false;
        for (int i = 0; i < n + EXTRA_ITERATIONS && fLeft > 1e-9; i++) {
            double q = Math.min(fSlice, fLeft);
            double vx = vVel.getX(), vy = vVel.getY(), v = vVel.length(), fMove = Math.min(v * q, fMaxMove);
            double dx = v < 1e-9 ? 0.0 : vx / v, dy = v < 1e-9 ? 1.0 : vy / v;
            Contact c = TerrainQuery.fan(this.mMask, vPos.getX(), vPos.getY(), r, dx, dy, Math.PI, this.mSettings.rayCount(), fMove);
            if (c == null) {
                move(vPos, dx * fMove, dy * fMove);
                fLeft -= q;
                continue;
            }
            double fAdvance = Math.max(0.0, Math.min(fMove, c.minDist() - r));
            move(vPos, dx * fAdvance, dy * fAdvance);
            double fUsed = fMove < 1e-9 ? 0.0 : q * fAdvance / fMove;
            fLeft -= fUsed;
            c = this.around(vPos, r, CONTACT_RANGE);
            if (c == null) {
                // I raggi obliqui, lunghi r + fMove, hanno visto terreno che il cerchio non tocca: nessun urto.
                move(vPos, dx * (fMove - fAdvance), dy * (fMove - fAdvance));
                fLeft -= q - fUsed;
                this.expel(vPos, r);
                continue;
            }
            bContact = true;
            double vn = vx * c.nx() + vy * c.ny();
            if (vn >= -1e-6) {
                // Contatto di striscio: non frena l'avanzamento.
                move(vPos, dx * (fMove - fAdvance), dy * (fMove - fAdvance));
                fLeft -= q - fUsed;
                this.expel(vPos, r);
                continue;
            }
            // Sotto bounceMinSpeed l'urto e' un appoggio: rimbalzare terrebbe sveglio il corpo per sempre.
            boolean bBounce = mBounce != null && -vn > this.mSettings.bounceMinSpeed();
            double fReturn = bBounce ? -vn * fBounciness : 0.0;
            // Coulomb: la velocita' tolta lungo il terreno e' proporzionale all'impulso contro il terreno,
            // non al numero di step, quindi non dipende da loop.ups.
            double tx = vx - vn * c.nx(), ty = vy - vn * c.ny(), fSlide = Math.hypot(tx, ty);
            double fKeep = fSlide < 1e-9 ? 0.0 : Math.max(0.0, 1.0 - fFriction * (fReturn - vn) / fSlide);
            vVel.set(tx * fKeep + c.nx() * fReturn, ty * fKeep + c.ny() * fReturn);
            if (bBounce) {
                mBounce.nBounces++;
                Log.debug(LogCategory.PHYSICS, "Rimbalzo " + mBounce.nBounces + " di " + mEntity);
            }
            this.expel(vPos, r);
        }
        if (mSleep != null) this.updateSleep(mEntity, mSleep, vPos, vVel, r, bContact);
        return mBounce == null || mBounce.nMaxBounces < 0 || mBounce.nBounces < mBounce.nMaxBounces;
    }

    /**
     * Dopo sleepSteps step calmi consecutivi il corpo si ferma del tutto. Conta l'appoggio, non il contatto
     * esatto: i micro-rimbalzi di un corpo fermo lo staccano di pochi centesimi di pixel ogni 2-4 step.
     * E' calmo anche chi trema sul posto: in una conca la velocita' istantanea supera la soglia ogni pochi step.
     */
    private void updateSleep(Entity mEntity, SleepComponent mSleep, Vector2D vPos, Vector2D vVel, double r, boolean bContact) {
        mSleep.bContact = bContact;
        boolean bStill = Math.hypot(vPos.getX() - mSleep.fAnchorX, vPos.getY() - mSleep.fAnchorY) <= STILL_RANGE;
        if ((bStill || vVel.length() < this.mSettings.sleepSpeed()) && this.supported(vPos, r)) {
            mSleep.nCalmSteps++;
        } else {
            mSleep.nCalmSteps = 0;
            mSleep.fAnchorX = vPos.getX();
            mSleep.fAnchorY = vPos.getY();
        }
        if (mSleep.nCalmSteps < this.mSettings.sleepSteps()) return;
        mSleep.bAsleep = true;
        vVel.set(0, 0);
        Log.debug(LogCategory.PHYSICS, "Addormentato: " + mEntity);
    }

    /** Vero se c'e' terreno sotto il corpo entro CONTACT_RANGE (stesso criterio per sonno e risveglio). */
    private boolean supported(Vector2D vPos, double r) {
        // Caso comune: terreno proprio sotto. Una sola lettura, conta per centinaia di corpi addormentati.
        if (this.mMask.isSolid((int) Math.floor(vPos.getX()), (int) Math.floor(vPos.getY() + r + CONTACT_RANGE))) return true;
        return TerrainQuery.fan(this.mMask, vPos.getX(), vPos.getY(), r, 0, 1, Math.PI, this.mSettings.rayCount(), CONTACT_RANGE) != null;
    }

    /** Risveglia il corpo se il terreno che lo reggeva non c'e' piu'. */
    private boolean wakes(Entity mEntity, Vector2D vPos, double r, SleepComponent mSleep) {
        if (this.supported(vPos, r)) return false;
        mSleep.bAsleep = false;
        mSleep.nCalmSteps = 0;
        Log.debug(LogCategory.PHYSICS, "Risvegliato: " + mEntity);
        return true;
    }

    private static void move(Vector2D vPos, double dx, double dy) {
        vPos.set(vPos.getX() + dx, vPos.getY() + dy);
    }

    /**
     * Contatto misurato tutto attorno al corpo. I raggi partono da una direzione fissa (il basso):
     * quelli rivolti alla velocita' darebbero una normale inclinata all'indietro, cioe' un attrito fantasma.
     */
    private Contact around(Vector2D vPos, double r, double fExtra) {
        return TerrainQuery.fan(this.mMask, vPos.getX(), vPos.getY(), r, 0, 1, 2.0 * Math.PI, 2 * this.mSettings.rayCount(), fExtra);
    }

    /** Riporta il cerchio fuori dal solido lungo la normale trovata tutto attorno. */
    private void expel(Vector2D vPos, double r) {
        for (int i = 0; i < MAX_EXPEL; i++) {
            Contact e = this.around(vPos, r, 0.0);
            if (e == null || e.minDist() >= r - SKIN) return;
            double fPush = r - e.minDist() + SKIN;
            move(vPos, e.nx() * fPush, e.ny() * fPush);
        }
    }
}
