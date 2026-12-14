package ecs;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class World {

    private static final int INITIAL_ENTITY_CAPACITY = 64;

    private int[] mGeneration;
    private boolean[] mAlive;
    private final Deque<Integer> mFreeIds;
    private int mNextId;

    private final Map<Class<? extends Component>, ComponentStore<? extends Component>> mStores;
    private final Map<Stage, List<GameSystem>> mSystemsByStage;

    public World() {
        this.mGeneration = new int[INITIAL_ENTITY_CAPACITY];
        this.mAlive = new boolean[INITIAL_ENTITY_CAPACITY];
        this.mFreeIds = new ArrayDeque<>();
        this.mNextId = 0;
        this.mStores = new HashMap<>();
        this.mSystemsByStage = new EnumMap<>(Stage.class);
        for (Stage mStage : Stage.values()) {
            this.mSystemsByStage.put(mStage, new ArrayList<>());
        }
    }

    // ---------------------------------------------------------------
    // Entity lifecycle
    // ---------------------------------------------------------------

    public Entity createEntity() {
        int iId;
        if (!mFreeIds.isEmpty()) {
            iId = mFreeIds.poll();
        } else {
            iId = mNextId++;
            ensureEntityCapacity(iId);
        }
        mAlive[iId] = true;
        return new Entity(iId, mGeneration[iId]);
    }

    /** Numero di entity vive. */
    public int getEntityCount() {
        return mNextId - mFreeIds.size();
    }

    public void destroyEntity(Entity mEntity) {
        requireAlive(mEntity);
        int iId = mEntity.id();
        for (ComponentStore<? extends Component> mStore : mStores.values()) {
            mStore.remove(iId);
        }
        mAlive[iId] = false;
        mGeneration[iId]++;
        mFreeIds.add(iId);
    }

    public boolean isAlive(Entity mEntity) {
        int iId = mEntity.id();
        return iId < mAlive.length && mAlive[iId] && mGeneration[iId] == mEntity.generation();
    }

    void requireAlive(Entity mEntity) {
        if (!isAlive(mEntity)) {
            throw new IllegalStateException("Entity non valida o distrutta: " + mEntity);
        }
    }

    int generationOf(int iId) {
        return mGeneration[iId];
    }

    private void ensureEntityCapacity(int iId) {
        if (iId < mGeneration.length) return;
        int iNewCapacity = Math.max(iId + 1, mGeneration.length * 2);
        mGeneration = Arrays.copyOf(mGeneration, iNewCapacity);
        mAlive = Arrays.copyOf(mAlive, iNewCapacity);
    }

    // ---------------------------------------------------------------
    // Component API
    // ---------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private <T extends Component> ComponentStore<T> storeFor(Class<T> mType) {
        return (ComponentStore<T>) mStores.computeIfAbsent(mType, mKey -> new ComponentStore<T>());
    }

    @SuppressWarnings("unchecked")
    public <T extends Component> void addComponent(Entity mEntity, T mComponent) {
        requireAlive(mEntity);
        Class<T> mType = (Class<T>) mComponent.getClass();
        storeFor(mType).add(mEntity.id(), mComponent);
    }

    public <T extends Component> T getComponent(Entity mEntity, Class<T> mType) {
        requireAlive(mEntity);
        return storeFor(mType).get(mEntity.id());
    }

    public boolean hasComponent(Entity mEntity, Class<? extends Component> mType) {
        if (!isAlive(mEntity)) return false;
        ComponentStore<? extends Component> mStore = mStores.get(mType);
        return mStore != null && mStore.has(mEntity.id());
    }

    public <T extends Component> void removeComponent(Entity mEntity, Class<T> mType) {
        requireAlive(mEntity);
        ComponentStore<? extends Component> mStore = mStores.get(mType);
        if (mStore != null) mStore.remove(mEntity.id());
    }

    // ---------------------------------------------------------------
    // System scheduler
    // ---------------------------------------------------------------

    public void registerSystem(GameSystem mSystem) {
        mSystemsByStage.get(mSystem.getStage()).add(mSystem);
    }

    public void update(double fDeltaTime) {
        runStage(Stage.PRE_UPDATE, fDeltaTime);
        runStage(Stage.UPDATE, fDeltaTime);
        runStage(Stage.PHYSICS, fDeltaTime);
        runStage(Stage.POST_UPDATE, fDeltaTime);
    }

    public void render(double fAlpha) {
        runStage(Stage.RENDER, fAlpha);
    }

    private void runStage(Stage mStage, double fDeltaTime) {
        for (GameSystem mSystem : mSystemsByStage.get(mStage)) {
            mSystem.update(this, fDeltaTime);
        }
    }

    // ---------------------------------------------------------------
    // Query
    // ---------------------------------------------------------------

    public <T extends Component> void each(Class<T> mType, EntityConsumer<T> mConsumer) {
        ComponentStore<T> mStore = storeFor(mType);
        for (int i = 0; i < mStore.size(); i++) {
            int iEntityId = mStore.entityIdAt(i);
            Entity mEntity = new Entity(iEntityId, generationOf(iEntityId));
            mConsumer.accept(mEntity, mStore.componentAt(i));
        }
    }

    public <A extends Component, B extends Component> View<A, B> view(Class<A> mTypeA, Class<B> mTypeB) {
        return new View<>(this, storeFor(mTypeA), storeFor(mTypeB));
    }
}
