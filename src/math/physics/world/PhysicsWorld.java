package math.physics.world;

import math.collision.broadphase.BroadphaseDetector;
import math.collision.broadphase.BruteForceBroadphase;
import math.collision.broadphase.CollisionPair;
import math.collision.manifold.CollisionManifold;
import math.collision.narrowphase.NarrowphaseDispatcher;
import math.physics.body.BodyType;
import math.physics.body.RigidBody;
import math.physics.forces.ForceGenerator;
import math.physics.forces.ForceRegistry;
import math.physics.forces.Gravity;
import math.shape.Shape;

import java.util.*;

public class PhysicsWorld {

    // --------------------------------------------------------
    // COSTANTI
    // --------------------------------------------------------
    private static final int    INITIAL_CAPACITY  = 64;
    private static final double DEFAULT_GRAVITY_X = 0.0;
    private static final double DEFAULT_GRAVITY_Y = 9.81;

    // --------------------------------------------------------
    // CORPI FISICI
    // --------------------------------------------------------
    private final List<RigidBody>  mBodies        = new ArrayList<>(INITIAL_CAPACITY);
    private final Queue<RigidBody> mPendingAdd    = new LinkedList<>();
    private final Queue<RigidBody> mPendingRemove = new LinkedList<>();

    // --------------------------------------------------------
    // SISTEMI
    // --------------------------------------------------------
    private BroadphaseDetector mBroadphase;
    private final ForceRegistry         mForceRegistry  = new ForceRegistry();
    private final ImpulseSolver         mSolver         = new ImpulseSolver();
    private final NarrowphaseDispatcher mDispatcher     = new NarrowphaseDispatcher(); // ← NUOVO

    // --------------------------------------------------------
    // STRUTTURE DI SUPPORTO PRE-ALLOCATE
    // --------------------------------------------------------
    private final List<CollisionPair>       mPairs       = new ArrayList<>();
    private final CollisionManifold mManifold    = new CollisionManifold();
    private final List<Shape>               mShapesCache = new ArrayList<>(INITIAL_CAPACITY);
    private final HashMap<Shape, RigidBody> mShapeToBody = new HashMap<>(INITIAL_CAPACITY);

    // Gravità globale pre-configurata:
    private final Gravity mGlobalGravity;

    // --------------------------------------------------------
    // COSTRUTTORI
    // --------------------------------------------------------

    public PhysicsWorld() {
        this(new BruteForceBroadphase(),
                DEFAULT_GRAVITY_X,
                DEFAULT_GRAVITY_Y);
    }

    public PhysicsWorld(BroadphaseDetector mBroadphase) {
        this(mBroadphase, DEFAULT_GRAVITY_X, DEFAULT_GRAVITY_Y);
    }

    public PhysicsWorld(BroadphaseDetector mBroadphase,
                        double fGravityX, double fGravityY) {
        this.mBroadphase    = mBroadphase;
        this.mGlobalGravity = new Gravity(fGravityX, fGravityY);
    }

    // --------------------------------------------------------
    // GESTIONE CORPI — API PUBBLICA (thread-safe)
    // --------------------------------------------------------

    public synchronized void addBody(RigidBody mBody) {
        if (mBody == null) {
            throw new IllegalArgumentException("RigidBody non può essere null.");
        }
        mPendingAdd.add(mBody);
    }

    public synchronized void removeBody(RigidBody mBody) {
        if (mBody == null) return;
        mPendingRemove.add(mBody);
    }

    private synchronized void flushPending() {
        while (!mPendingAdd.isEmpty()) {
            RigidBody mBody = mPendingAdd.poll();
            mBodies.add(mBody);
            mShapeToBody.put(mBody.getShape(), mBody);
            if (mBody.getType() == BodyType.DYNAMIC) {
                mForceRegistry.add(mGlobalGravity, mBody);
            }
        }

        while (!mPendingRemove.isEmpty()) {
            RigidBody mBody = mPendingRemove.poll();
            mBodies.remove(mBody);
            mShapeToBody.remove(mBody.getShape());
            mForceRegistry.removeAllForBody(mBody);
        }
    }

    // --------------------------------------------------------
    // GESTIONE FORZE — API PUBBLICA
    // --------------------------------------------------------

    public void addForce(ForceGenerator mGenerator, RigidBody mBody) {
        mForceRegistry.add(mGenerator, mBody);
    }

    public void removeForce(ForceGenerator mGenerator, RigidBody mBody) {
        mForceRegistry.remove(mGenerator, mBody);
    }

    public void addGlobalForce(ForceGenerator mGenerator) {
        for (RigidBody mBody : mBodies) {
            if (mBody.getType() == BodyType.DYNAMIC) {
                mForceRegistry.add(mGenerator, mBody);
            }
        }
    }

    public void setGravity(double fGravityX, double fGravityY) {
        mGlobalGravity.setGravity(fGravityX, fGravityY);
    }

    // --------------------------------------------------------
    // BROADPHASE — API PUBBLICA
    // --------------------------------------------------------

    public void setBroadphase(BroadphaseDetector mBroadphase) {
        if (mBroadphase == null) {
            throw new IllegalArgumentException(
                    "BroadphaseDetector non può essere null.");
        }
        this.mBroadphase = mBroadphase;
    }

    public BroadphaseDetector getBroadphase() {
        return this.mBroadphase;
    }

    // --------------------------------------------------------
    // NARROWPHASE DISPATCHER — API PUBBLICA               // ← NUOVO
    // --------------------------------------------------------

    /**
     * Espone il dispatcher per permettere la registrazione
     * di handler personalizzati dall'esterno — principio Open/Closed.
     *
     * Esempio d'uso:
     * world.getDispatcher().registerHandler(
     *     ShapeType.CAPSULE, ShapeType.CIRCLE,
     *     (a, b, m) -> CapsuleVsCircle.collide((Capsule) a, (Circle) b, m)
     * );
     */
    public NarrowphaseDispatcher getDispatcher() {
        return this.mDispatcher;
    }

    // --------------------------------------------------------
    // STEP — PIPELINE PRINCIPALE
    // --------------------------------------------------------

    /**
     * Esegue un passo della simulazione fisica.
     * Deve essere chiamato dal GameLoop thread ad ogni frame.
     *
     * Pipeline:
     * 1. flushPending()            — applica add/remove differiti
     * 2. forceRegistry.applyAll()  — applica forze ai corpi
     * 3. integrate(dt)             — aggiorna posizioni e rotazioni
     * 4. broadphase.update()       — aggiorna strutture broadphase
     * 5. broadphase.computePairs() — trova coppie candidate
     * 6. dispatcher.dispatch()     — verifica collisioni reali
     * 7. solver.resolve()          — risolve collisioni con impulsi
     */
    public void step(double fDeltaTime) {
        // 1. Applica modifiche pendenti:
        flushPending();

        // 2. Applica forze:
        mForceRegistry.applyAll(fDeltaTime);

        // 3. Integra la fisica:
        for (RigidBody mBody : mBodies) {
            mBody.integrate(fDeltaTime);
        }

        // 4. Aggiorna il broadphase con le nuove posizioni:
        extractShapes();
        mBroadphase.update(mShapesCache);

        // 5. Calcola coppie candidate:
        mBroadphase.computePairs(mShapesCache, mPairs);

        // 6 + 7. Narrowphase e risoluzione:
        for (CollisionPair mPair : mPairs) {
            mManifold.clear();

            // ← MODIFICATO: delega al dispatcher invece del metodo privato
            boolean bColliding = mDispatcher.dispatch(
                    mPair.mShapeA, mPair.mShapeB, mManifold);

            if (bColliding) {
                RigidBody mBodyA = mShapeToBody.get(mPair.mShapeA);
                RigidBody mBodyB = mShapeToBody.get(mPair.mShapeB);
                if (mBodyA != null && mBodyB != null) {
                    mSolver.resolve(mBodyA, mBodyB, mManifold);
                }
            }
        }
    }

    // --------------------------------------------------------
    // UTILITY PRIVATE
    // --------------------------------------------------------

    private void extractShapes() {
        mShapesCache.clear();
        for (RigidBody mBody : mBodies) {
            mShapesCache.add(mBody.getShape());
        }
    }

    // --------------------------------------------------------
    // GETTER
    // --------------------------------------------------------
    public List<RigidBody> getBodies()        { return mBodies;         }
    public ForceRegistry getForceRegistry() { return mForceRegistry;  }
    public int                   getBodyCount()     { return mBodies.size();  }
    public Gravity getGlobalGravity() { return mGlobalGravity;  }
}