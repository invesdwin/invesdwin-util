package de.invesdwin.util.collections.eviction;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.collections.factory.primitive.HighConcurrencyPrimitiveLockCollectionFactory;
import de.invesdwin.util.collections.factory.primitive.IPrimitiveLockCollectionFactory;
import de.invesdwin.util.concurrent.lock.ILock;
import de.invesdwin.util.lang.Objects;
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
        // preallocate for the 2x soft eviction bound so peak occupancy never grows or shrinks a stripe
        final int initialCapacity = Integers.max(maximumSize * 2, ILockCollectionFactory.DEFAULT_INITIAL_SIZE);
        final int concurrencyLevel = IPrimitiveLockCollectionFactory
                .getConcurrencyLevelForInitialCapacity(initialCapacity);
        return HighConcurrencyPrimitiveLockCollectionFactory.INSTANCE.newObject2ObjectMap(initialCapacity,
                STRIPE_LOAD_FACTOR, concurrencyLevel);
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
    public void putAll(final Map<? extends K, ? extends V> map) {
        java.util.Objects.requireNonNull(map, "map");
        lock.lock();
        try {
            for (final Entry<? extends K, ? extends V> entry : map.entrySet()) {
                java.util.Objects.requireNonNull(entry.getKey(), "key");
                java.util.Objects.requireNonNull(entry.getValue(), "value");
                super.put(entry.getKey(), entry.getValue());
            }
        } finally {
            lock.unlock();
        }
    }

    @Override
    public boolean remove(final Object key, final Object value) {
        java.util.Objects.requireNonNull(key, "key");
        java.util.Objects.requireNonNull(value, "value");
        lock.lock();
        try {
            final V current = super.get(key);
            if (current != null && Objects.equals(current, value)) {
                super.remove(key);
                return true;
            }
            return false;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public boolean replace(final K key, final V oldValue, final V newValue) {
        java.util.Objects.requireNonNull(key, "key");
        java.util.Objects.requireNonNull(oldValue, "oldValue");
        java.util.Objects.requireNonNull(newValue, "newValue");
        lock.lock();
        try {
            final V current = super.get(key);
            if (current != null && Objects.equals(current, oldValue)) {
                super.put(key, newValue);
                return true;
            }
            return false;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public V replace(final K key, final V value) {
        java.util.Objects.requireNonNull(key, "key");
        java.util.Objects.requireNonNull(value, "value");
        lock.lock();
        try {
            final V current = super.get(key);
            if (current == null) {
                return null;
            }
            super.put(key, value);
            return current;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void replaceAll(final BiFunction<? super K, ? super V, ? extends V> function) {
        java.util.Objects.requireNonNull(function, "function");
        final List<K> keys;
        lock.lock();
        try {
            keys = new ArrayList<>(super.keySet());
        } finally {
            lock.unlock();
        }
        for (final K key : keys) {
            while (true) {
                final V current;
                lock.lock();
                try {
                    current = super.get(key);
                } finally {
                    lock.unlock();
                }
                if (current == null) {
                    break;
                }
                //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
                final V newValue = function.apply(key, current);
                lock.lock();
                try {
                    final V recheck = super.get(key);
                    if (recheck == null || !Objects.equals(current, recheck)) {
                        continue;
                    }
                    if (newValue == null) {
                        super.remove(key);
                    } else {
                        super.put(key, newValue);
                    }
                    break;
                } finally {
                    lock.unlock();
                }
            }
        }
    }

    @Override
    public V computeIfAbsent(final K key, final Function<? super K, ? extends V> mappingFunction) {
        java.util.Objects.requireNonNull(key, "key");
        java.util.Objects.requireNonNull(mappingFunction, "mappingFunction");
        final V current;
        lock.lock();
        try {
            current = super.get(key);
        } finally {
            lock.unlock();
        }
        if (current != null) {
            return current;
        }
        //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
        final V newValue = mappingFunction.apply(key);
        if (newValue == null) {
            return null;
        }
        lock.lock();
        try {
            final V recheck = super.get(key);
            if (recheck != null) {
                return recheck;
            }
            super.put(key, newValue);
            return newValue;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public V computeIfPresent(final K key,
            final BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
        java.util.Objects.requireNonNull(key, "key");
        java.util.Objects.requireNonNull(remappingFunction, "remappingFunction");
        while (true) {
            final V current;
            lock.lock();
            try {
                current = super.get(key);
            } finally {
                lock.unlock();
            }
            if (current == null) {
                return null;
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final V newValue = remappingFunction.apply(key, current);
            lock.lock();
            try {
                final V recheck = super.get(key);
                if (recheck == null || !Objects.equals(current, recheck)) {
                    continue;
                }
                if (newValue == null) {
                    super.remove(key);
                    return null;
                }
                super.put(key, newValue);
                return newValue;
            } finally {
                lock.unlock();
            }
        }
    }

    @Override
    public V compute(final K key, final BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
        java.util.Objects.requireNonNull(key, "key");
        java.util.Objects.requireNonNull(remappingFunction, "remappingFunction");
        while (true) {
            final V current;
            lock.lock();
            try {
                current = super.get(key);
            } finally {
                lock.unlock();
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final V newValue = remappingFunction.apply(key, current);
            lock.lock();
            try {
                if (!Objects.equals(current, super.get(key))) {
                    continue;
                }
                if (newValue == null) {
                    if (current != null) {
                        super.remove(key);
                    }
                    return null;
                }
                super.put(key, newValue);
                return newValue;
            } finally {
                lock.unlock();
            }
        }
    }

    @Override
    public V merge(final K key, final V value,
            final BiFunction<? super V, ? super V, ? extends V> remappingFunction) {
        java.util.Objects.requireNonNull(key, "key");
        java.util.Objects.requireNonNull(value, "value");
        java.util.Objects.requireNonNull(remappingFunction, "remappingFunction");
        while (true) {
            final V current;
            lock.lock();
            try {
                current = super.get(key);
            } finally {
                lock.unlock();
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final V newValue = current != null ? remappingFunction.apply(current, value) : value;
            lock.lock();
            try {
                if (!Objects.equals(current, super.get(key))) {
                    continue;
                }
                if (current != null && newValue == null) {
                    super.remove(key);
                    return null;
                }
                super.put(key, newValue);
                return newValue;
            } finally {
                lock.unlock();
            }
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
