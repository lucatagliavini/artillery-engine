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
import ecs.components.GravityComponent;
import ecs.components.SleepComponent;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;
import ecs.systems.PhysicsEvents.Cause;
import ecs.systems.PhysicsEvents.Impact;
import ecs.systems.PhysicsEvents.Removed;
import math.Vector2D;
import terrain.TerrainMask;
import terrain.TerrainQuery;
import terrain.TerrainQuery.Contact;

import java.util.ArrayList;
import java.util.List;

/**********************************************************************************************
 * Muove i corpi circolari contro la maschera (design sez. 5.5): sotto-passi lunghi al massimo
 * mezzo raggio; in ognuno il corpo avanza fino al punto esatto di contatto, mai oltre, quindi non entra
 * nella roccia. La normale e' mediata su raggi tutto attorno; poi rimbalzo e attrito. Dopo
 * un urto il corpo prosegue con la nuova velocita' per il tempo rimasto dello step. Corpi non validi o fuori
 * dalla mappa vengono rimossi (urti e rimozioni vanno in PhysicsEvents); quelli fermi si addormentano finche' il terreno li regge.
 */
public final class TerrainCollisionSystem implements GameSystem {

    /** Iterazioni oltre i sotto-passi, per consumare il tempo rimasto dopo gli urti. */
    private static final int EXTRA_ITERATIONS = 4;
    private static final int MAX_EXPEL = 4;
    /** Deviazioni massime lungo il terreno per completare uno spostamento. */
    private static final int MAX_SLIDES = 3;
    /** Aria lasciata tra corpo e terreno (px): gli errori di arrotondamento non diventano compenetrazione. */
    private static final double SKIN = 0.01;
    /** Distanza oltre il raggio entro cui il terreno conta per la normale di contatto (px). */
    private static final double CONTACT_RANGE = 1.0;
    /** Spostamento entro cui un corpo che trema conta come fermo (px). */
    private static final double STILL_RANGE = 2.0;

    private final TerrainMask mMask;
    private final PhysicsSettings mSettings;
    private final PhysicsEvents mEvents;
    private final List<Entity> mRemoved = new ArrayList<>();


    public TerrainCollisionSystem(TerrainMask mMask, PhysicsSettings mSettings, PhysicsEvents mEvents) {
        this.mMask = mMask;
        this.mSettings = mSettings;
        this.mEvents = mEvents;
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
            GravityComponent mGravity = mWorld.getComponent(mEntity, GravityComponent.class);
            if (!this.step(mEntity, mTransform.vPosition, mVelocity.vVelocity, mCollider,
                    mWorld.getComponent(mEntity, BounceComponent.class), mSleep,
                    mGravity == null ? 0.0 : this.mSettings.gravity() * mGravity.fScale, fDeltaTime)) {
                this.mRemoved.add(mEntity);
            }
        });
        this.mRemoved.forEach(mWorld::destroyEntity);
        this.mRemoved.clear();
    }

    /** Avanza un corpo di uno step; false se va rimosso. */
    private boolean step(Entity mEntity, Vector2D vPos, Vector2D vVel, CircleColliderComponent mCollider,
                         BounceComponent mBounce, SleepComponent mSleep, double fGravity, double fDt) {
        double r = mCollider.fRadius;
        double fSpeed = vVel.length();
        if (!Double.isFinite(vPos.getX()) || !Double.isFinite(vPos.getY()) || !Double.isFinite(fSpeed)
                || !Double.isFinite(r) || r <= 0) {
            Log.warn(LogCategory.PHYSICS, "Corpo non valido rimosso: " + mEntity + " pos=(" + vPos.getX() + ", " + vPos.getY()
                    + ") vel=(" + vVel.getX() + ", " + vVel.getY() + ") raggio=" + r);
            this.mEvents.add(new Removed(mEntity, vPos.getX(), vPos.getY(), Cause.INVALID));
            return false;
        }
        if (vPos.getY() - r > this.mMask.height()) {
            Log.debug(LogCategory.PHYSICS, "Corpo uscito sotto la mappa: " + mEntity);
            this.mEvents.add(new Removed(mEntity, vPos.getX(), vPos.getY(), Cause.OUT_OF_MAP));
            return false;
        }
        if (vPos.getX() < 0 || vPos.getX() >= this.mMask.width() || vPos.getY() < 0) {
            // Muovendosi non ci si arriva: e' stato creato li'.
            Log.warn(LogCategory.PHYSICS, "Corpo oltre i bordi della mappa rimosso: " + mEntity + " pos=(" + vPos.getX() + ", " + vPos.getY() + ")");
            this.mEvents.add(new Removed(mEntity, vPos.getX(), vPos.getY(), Cause.OUT_OF_MAP));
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
        boolean bContact = false, bStuck = false;
        Impact mImpact = null;
        this.expel(vPos, r);
        for (int i = 0; i < n + EXTRA_ITERATIONS && fLeft > 1e-9; i++) {
            double q = Math.min(fSlice, fLeft);
            double vx = vVel.getX(), vy = vVel.getY(), v = vVel.length(), fMove = Math.min(v * q, fMaxMove);
            if (v < 1e-9) break;
            double dx = vx / v, dy = vy / v;
            double fHit = TerrainQuery.sweep(this.mMask, vPos.getX(), vPos.getY(), r, dx, dy, fMove + SKIN);
            double fAdvance = Math.max(0.0, Math.min(fMove, fHit - SKIN));
            move(vPos, dx * fAdvance, dy * fAdvance);
            double fUsed = fMove < 1e-9 ? 0.0 : q * fAdvance / fMove;
            fLeft -= fUsed;
            Contact c = fHit == Double.POSITIVE_INFINITY ? null : this.touch(vPos, r, CONTACT_RANGE);
            if (c == null) {
                fLeft -= q - fUsed;
                continue;
            }
            bContact = true;
            double nx = c.nx(), ny = c.ny(), vn = vx * nx + vy * ny;
            mCollider.fNormalX = nx;
            mCollider.fNormalY = ny;
            if (vn >= -1e-6) {
                // Contatto di striscio: non frena, il corpo scorre lungo il terreno.
                double fRest = fMove - fAdvance;
                fLeft -= q - fUsed;
                double fStraightY = vPos.getY() + dy * fRest;
                if (this.slide(vPos, r, dx * fRest, dy * fRest) > 0.01 * fRest) {
                    payHeight(vVel, fGravity * (fStraightY - vPos.getY()));
                    continue;
                }
                // Fermato da una sporgenza che la normale media non vede: urto contro quella. Se succede due
                // volte nello stesso step il corpo e' incastrato: senza fermarlo accumulerebbe velocita' da fermo.
                Vector2D vBlocker = TerrainQuery.blocker(this.mMask, vPos.getX(), vPos.getY(), r, 2.0 * SKIN, dx, dy);
                if (bStuck || vBlocker == null) {
                    vVel.set(0, 0);
                    break;
                }
                bStuck = true;
                fLeft += q - fUsed;
                nx = vBlocker.getX();
                ny = vBlocker.getY();
                vn = vx * nx + vy * ny;
            }
            if (mImpact == null || -vn > mImpact.speed()) {
                mImpact = new Impact(mEntity, vPos.getX() - c.nearX() * c.minDist(), vPos.getY() - c.nearY() * c.minDist(), nx, ny, -vn);
            }
            // Sotto bounceMinSpeed l'urto e' un appoggio: rimbalzare terrebbe sveglio il corpo per sempre.
            boolean bBounce = mBounce != null && -vn > this.mSettings.bounceMinSpeed();
            double fReturn = bBounce ? -vn * fBounciness : 0.0;
            // Coulomb: la velocita' tolta lungo il terreno e' proporzionale all'impulso contro il terreno,
            // non al numero di step, quindi non dipende da loop.ups.
            double tx = vx - vn * nx, ty = vy - vn * ny, fSlide = Math.hypot(tx, ty);
            double fKeep = fSlide < 1e-9 ? 0.0 : Math.max(0.0, 1.0 - fFriction * (fReturn - vn) / fSlide);
            vVel.set(tx * fKeep + nx * fReturn, ty * fKeep + ny * fReturn);
            if (bBounce) {
                mBounce.nBounces++;
                Log.debug(LogCategory.PHYSICS, "Rimbalzo " + mBounce.nBounces + " di " + mEntity);
            }
        }
        // Un corpo che si assesta tocca a ogni step: conta l'inizio del contatto, poi solo i veri rimbalzi.
        if (mImpact != null && (!mCollider.bContact || mImpact.speed() > this.mSettings.bounceMinSpeed())) this.mEvents.add(mImpact);
        mCollider.bContact = bContact;
        if (mSleep != null) this.updateSleep(mEntity, mSleep, vPos, vVel, r);
        return mBounce == null || mBounce.nMaxBounces < 0 || mBounce.nBounces < mBounce.nMaxBounces;
    }

    /**
     * Dopo sleepSteps step calmi consecutivi il corpo si ferma del tutto. Conta l'appoggio, non il contatto
     * esatto: i micro-rimbalzi di un corpo fermo lo staccano di pochi centesimi di pixel ogni 2-4 step.
     * E' calmo anche chi trema sul posto: in una conca la velocita' istantanea supera la soglia ogni pochi step.
     */
    private void updateSleep(Entity mEntity, SleepComponent mSleep, Vector2D vPos, Vector2D vVel, double r) {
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
        return TerrainQuery.supported(this.mMask, vPos.getX(), vPos.getY(), r, CONTACT_RANGE);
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
     * Girando attorno a una sporgenza il corpo arriva piu' in alto o piu' in basso di quanto dica la sua
     * velocita': il dislivello si paga o si riscuote in velocita', altrimenti il terreno regalerebbe quota.
     * @param fWork gravita' per dislivello in salita (px^2/s^2)
     */
    private static void payHeight(Vector2D vVel, double fWork) {
        double v2 = vVel.getX() * vVel.getX() + vVel.getY() * vVel.getY();
        double fScale = Math.sqrt(Math.max(0.0, v2 - 2.0 * fWork) / v2);
        vVel.set(vVel.getX() * fScale, vVel.getY() * fScale);
    }

    private Contact touch(Vector2D vPos, double r, double fExtra) {
        return TerrainQuery.touch(this.mMask, vPos.getX(), vPos.getY(), r, fExtra, 2 * this.mSettings.rayCount());
    }

    /**
     * Sposta il corpo di (mx, my) girando attorno a cio' che incontra, senza toccare la velocita'.
     * @return strada percorsa
     */
    private double slide(Vector2D vPos, double r, double mx, double my) {
        double fDone = 0.0;
        for (int i = 0; i < MAX_SLIDES; i++) {
            Vector2D n = TerrainQuery.blocker(this.mMask, vPos.getX(), vPos.getY(), r, 2.0 * SKIN, mx, my);
            if (n != null) {
                double fInto = mx * n.getX() + my * n.getY();
                mx -= fInto * n.getX();
                my -= fInto * n.getY();
            }
            double fLength = Math.hypot(mx, my);
            if (fLength < 1e-9) break;
            double dx = mx / fLength, dy = my / fLength;
            double fHit = TerrainQuery.sweep(this.mMask, vPos.getX(), vPos.getY(), r, dx, dy, fLength + SKIN);
            double fAdvance = Math.max(0.0, Math.min(fLength, fHit - SKIN));
            move(vPos, dx * fAdvance, dy * fAdvance);
            fDone += fAdvance;
            if (fHit == Double.POSITIVE_INFINITY) break;
            mx -= dx * fAdvance;
            my -= dy * fAdvance;
        }
        return fDone;
    }

    /** Porta fuori dal solido un corpo che vi si trova gia' dentro (creato li'): muovendosi non ci entra mai. */
    private void expel(Vector2D vPos, double r) {
        for (int i = 0; i < MAX_EXPEL; i++) {
            Contact c = this.touch(vPos, r, 0.0);
            if (c == null) return;
            double fPush = r - c.minDist() + SKIN;
            move(vPos, c.nx() * fPush, c.ny() * fPush);
        }
    }
}
