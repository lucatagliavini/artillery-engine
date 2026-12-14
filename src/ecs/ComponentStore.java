package ecs;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ComponentStore<T extends Component> {

    private static final int INITIAL_SPARSE_CAPACITY = 64;
    private static final int NULL_INDEX = -1;

    private int[] mSparse;
    private final List<T> mDense;
    private final List<Integer> mDenseToEntity;

    public ComponentStore() {
        this.mSparse = new int[INITIAL_SPARSE_CAPACITY];
        Arrays.fill(this.mSparse, NULL_INDEX);
        this.mDense = new ArrayList<>();
        this.mDenseToEntity = new ArrayList<>();
    }

    public void add(int iEntityId, T mComponent) {
        ensureCapacity(iEntityId);
        if (has(iEntityId)) {
            throw new IllegalStateException(
                    "Entity id " + iEntityId + " ha gia' un componente di questo tipo.");
        }
        int iIndex = mDense.size();
        mDense.add(mComponent);
        mDenseToEntity.add(iEntityId);
        mSparse[iEntityId] = iIndex;
    }

    public void remove(int iEntityId) {
        if (!has(iEntityId)) return;
        int iIndex = mSparse[iEntityId];
        int iLastIndex = mDense.size() - 1;
        int iLastEntityId = mDenseToEntity.get(iLastIndex);

        // Swap-with-last per restare densi:
        mDense.set(iIndex, mDense.get(iLastIndex));
        mDenseToEntity.set(iIndex, iLastEntityId);
        mSparse[iLastEntityId] = iIndex;

        mDense.remove(iLastIndex);
        mDenseToEntity.remove(iLastIndex);
        mSparse[iEntityId] = NULL_INDEX;
    }

    public T get(int iEntityId) {
        if (!has(iEntityId)) return null;
        return mDense.get(mSparse[iEntityId]);
    }

    public boolean has(int iEntityId) {
        return iEntityId >= 0 && iEntityId < mSparse.length && mSparse[iEntityId] != NULL_INDEX;
    }

    public int size() {
        return mDense.size();
    }

    public int entityIdAt(int iDenseIndex) {
        return mDenseToEntity.get(iDenseIndex);
    }

    public T componentAt(int iDenseIndex) {
        return mDense.get(iDenseIndex);
    }

    private void ensureCapacity(int iEntityId) {
        if (iEntityId < mSparse.length) return;
        int iOldLength = mSparse.length;
        int iNewCapacity = Math.max(iEntityId + 1, mSparse.length * 2);
        mSparse = Arrays.copyOf(mSparse, iNewCapacity);
        Arrays.fill(mSparse, iOldLength, iNewCapacity, NULL_INDEX);
    }
}
