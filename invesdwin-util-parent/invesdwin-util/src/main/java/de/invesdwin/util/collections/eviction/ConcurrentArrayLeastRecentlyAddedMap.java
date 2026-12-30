package de.invesdwin.util.collections.eviction;

import java.util.Collection;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2ObjectMap;
import de.invesdwin.util.concurrent.lock.ILock;
import de.invesdwin.util.math.Integers;

/**
 * Uses lock-free concurrent reads and serialized writes to the least-recently-added key ring.
 */
@ThreadSafe
public class ConcurrentArrayLeastRecentlyAddedMap<K, V> extends ArrayLeastRecentlyAddedMap<K, V> {

    private static final float STRIPE_LOAD_FACTOR = 0.99f;

    private final ILock lock;

    public ConcurrentArrayLeastRecentlyAddedMap(final int maximumSize) {
        super(maximumSize);
        lock = ILockCollectionFactory.getInstance(true)
                .newLock(ConcurrentArrayLeastRecentlyAddedMap.class.getSimpleName() + "_"
                        + System.identityHashCode(this));
    }

    @Override
    protected Map<K, V> newMap(final int maximumSize) {
        final int defaultConcurrencyLevel = ILockCollectionFactory.getDefaultConcurrencyLevel();
        final int bucketTarget = maximumSize <= 0 ? 1
                : Integers.max(1, (int) ((maximumSize * 2L) / ILockCollectionFactory.DEFAULT_INITIAL_SIZE));
        int concurrencyLevel = 1;
        while (concurrencyLevel < bucketTarget && concurrencyLevel < defaultConcurrencyLevel) {
            concurrencyLevel <<= 1;
        }
        concurrencyLevel = Integers.min(concurrencyLevel, defaultConcurrencyLevel);
        // preallocate for the 2x soft eviction bound so peak occupancy never grows or shrinks a stripe
        final int initialCapacity = Integers.max(maximumSize * 2, ILockCollectionFactory.DEFAULT_INITIAL_SIZE);
        return new ConcurrentObject2ObjectMap<>(concurrencyLevel, initialCapacity, STRIPE_LOAD_FACTOR);
    }

    @Override
    public V put(final K key, final V value) {
        if (key == null) {
            throw new NullPointerException("key");
        }
        if (value == null) {
            throw new NullPointerException("value");
        }
        lock.lock();
        try {
            return super.put(key, value);
        } finally {
            lock.unlock();
        }
    }

    @Override
    public V putIfAbsent(final K key, final V value) {
        if (key == null) {
            throw new NullPointerException("key");
        }
        if (value == null) {
            throw new NullPointerException("value");
        }
        lock.lock();
        try {
            return super.putIfAbsent(key, value);
        } finally {
            lock.unlock();
        }
    }

    @Override
    public V remove(final Object key) {
        lock.lock();
        try {
            return super.remove(key);
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void clear() {
        lock.lock();
        try {
            super.clear();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public int getMaximumSize() {
        lock.lock();
        try {
            return super.getMaximumSize();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void setMaximumSize(final int maximumSize) {
        lock.lock();
        try {
            super.setMaximumSize(maximumSize);
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Set<Entry<K, V>> entrySet() {
        return ILockCollectionFactory.getInstance(true).lockedSet(super.entrySet(), lock);
    }

    @Override
    public Set<K> keySet() {
        return ILockCollectionFactory.getInstance(true).lockedSet(super.keySet(), lock);
    }

    @Override
    public Collection<V> values() {
        return ILockCollectionFactory.getInstance(true).lockedCollection(super.values(), lock);
    }

    @Override
    public boolean isThreadSafe() {
        return true;
    }

}
