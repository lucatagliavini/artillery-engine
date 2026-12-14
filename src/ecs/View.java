package ecs;

public class View<A extends Component, B extends Component> {

    private final World mWorld;
    private final ComponentStore<A> mStoreA;
    private final ComponentStore<B> mStoreB;

    View(World mWorld, ComponentStore<A> mStoreA, ComponentStore<B> mStoreB) {
        this.mWorld = mWorld;
        this.mStoreA = mStoreA;
        this.mStoreB = mStoreB;
    }

    public void forEach(EntityBiConsumer<A, B> mConsumer) {
        if (mStoreA.size() <= mStoreB.size()) {
            for (int i = 0; i < mStoreA.size(); i++) {
                int iEntityId = mStoreA.entityIdAt(i);
                if (!mStoreB.has(iEntityId)) continue;
                Entity mEntity = new Entity(iEntityId, mWorld.generationOf(iEntityId));
                mConsumer.accept(mEntity, mStoreA.componentAt(i), mStoreB.get(iEntityId));
            }
        } else {
            for (int i = 0; i < mStoreB.size(); i++) {
                int iEntityId = mStoreB.entityIdAt(i);
                if (!mStoreA.has(iEntityId)) continue;
                Entity mEntity = new Entity(iEntityId, mWorld.generationOf(iEntityId));
                mConsumer.accept(mEntity, mStoreA.get(iEntityId), mStoreB.componentAt(i));
            }
        }
    }
}
