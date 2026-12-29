package de.invesdwin.util.collections.eviction;

import java.util.Collection;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.concurrent.lock.ILock;

/**
 * Uses lock-free concurrent reads and serialized writes to the least-recently-added key ring.
 */
@ThreadSafe
public class ConcurrentArrayLeastRecentlyAddedMap<K, V> extends ArrayLeastRecentlyAddedMap<K, V> {

    private final ILock lock;

    public ConcurrentArrayLeastRecentlyAddedMap(final int maximumSize) {
        super(maximumSize);
        lock = ILockCollectionFactory.getInstance(true)
                .newLock(ConcurrentArrayLeastRecentlyAddedMap.class.getSimpleName() + "_"
                        + System.identityHashCode(this));
    }

    @Override
    protected Map<K, V> newMap() {
        return ILockCollectionFactory.getInstance(true)
                .newConcurrentMap(ILockCollectionFactory.DEFAULT_INITIAL_SIZE,
                        ILockCollectionFactory.DEFAULT_LOAD_FACTOR,
                        ILockCollectionFactory.DEFAULT_CONCURRENCY_LEVEL);
    }

    @Override
    public V put(final K key, final V value) {
        lock.lock();
        try {
            return super.put(key, value);
        } finally {
            lock.unlock();
        }
    }

    @Override
    public V putIfAbsent(final K key, final V value) {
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
