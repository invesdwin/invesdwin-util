package de.invesdwin.util.collections.fast.concurrent.locked.readwrite;

import java.io.Serializable;
import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;

import javax.annotation.concurrent.GuardedBy;
import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.bean.tuple.ImmutableEntry;
import de.invesdwin.util.bean.tuple.NodeImmutableEntry;
import de.invesdwin.util.collections.Collections;
import de.invesdwin.util.collections.fast.IFastIterableMap;
import de.invesdwin.util.collections.iterable.buffer.NodeBufferingIterator;
import de.invesdwin.util.collections.iterable.collection.ArrayCloseableIterator;
import de.invesdwin.util.collections.primitive.APrimitiveConcurrentMap;
import de.invesdwin.util.concurrent.lock.Locks;
import de.invesdwin.util.concurrent.lock.readwrite.IReadWriteLock;

/**
 * Boosts the iteration speed over the values by keeping a fast iterator instance that only gets modified when changes
 * to the map occur.
 * 
 * The iterator returned from this map is also suitable for concurrent modification during iteration.
 */
@ThreadSafe
public abstract class AReadWriteLockedFastIterableDelegateMap<K, V> implements IFastIterableMap<K, V> {

    //arraylist wins in raw iterator speed compared to bufferingIterator since no remove is needed, though we need protection against concurrent modification
    @GuardedBy("lock")
    private transient NodeBufferingIterator<NodeImmutableEntry<K, V>> fastIterable;
    @GuardedBy("lock")
    private transient Entry<K, V>[] entryArray;
    @GuardedBy("lock")
    private transient K[] keyArray;
    @GuardedBy("lock")
    private transient V[] valueArray;
    @GuardedBy("lock")
    private final Map<K, V> delegate;
    private final IReadWriteLock lock;

    private final Set<Entry<K, V>> entrySet = new EntrySet();
    private final Set<K> keySet = new KeySet();
    private final Collection<V> values = new ValuesCollection();

    protected AReadWriteLockedFastIterableDelegateMap(final Map<K, V> delegate) {
        this.delegate = delegate;
        refreshFastIterable();
        this.lock = Locks.newReentrantReadWriteLock(getClass().getSimpleName());
    }

    protected AReadWriteLockedFastIterableDelegateMap(final Map<K, V> delegate, final IReadWriteLock lock) {
        this.delegate = delegate;
        refreshFastIterable();
        this.lock = lock;
    }

    public AReadWriteLockedFastIterableDelegateMap() {
        this.delegate = newDelegate();
        refreshFastIterable();
        this.lock = Locks.newReentrantReadWriteLock(getClass().getSimpleName());
    }

    public AReadWriteLockedFastIterableDelegateMap(final IReadWriteLock lock) {
        this.delegate = newDelegate();
        refreshFastIterable();
        this.lock = lock;
    }

    protected abstract Map<K, V> newDelegate();

    @Override
    public V put(final K key, final V value) {
        lock.writeLock().lock();
        try {
            final V prev = delegate.put(key, value);
            if (prev == null) {
                addToFastIterable(key, value);
            } else if (prev != value) {
                refreshFastIterable();
            }
            return prev;
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public V putIfAbsent(final K key, final V value) {
        lock.writeLock().lock();
        try {
            final V prev = delegate.putIfAbsent(key, value);
            if (prev == null) {
                addToFastIterable(key, value);
            } else if (prev != value) {
                refreshFastIterable();
            }
            return prev;
        } finally {
            lock.writeLock().unlock();
        }
    }

    protected void addToFastIterable(final K key, final V value) {
        if (fastIterable != null) {
            fastIterable.add(NodeImmutableEntry.of(key, value));
        }
        entryArray = null;
        keyArray = null;
        valueArray = null;
    }

    @Override
    public void clear() {
        lock.writeLock().lock();
        try {
            if (delegate.isEmpty()) {
                return;
            }
            delegate.clear();
            if (fastIterable != null) {
                fastIterable = new NodeBufferingIterator<NodeImmutableEntry<K, V>>();
            }
            entryArray = null;
            keyArray = null;
            valueArray = null;
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public V remove(final Object key) {
        lock.writeLock().lock();
        try {
            final V removed = delegate.remove(key);
            if (removed != null) {
                refreshFastIterable();
            }
            return removed;
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public boolean replace(final K key, final V oldValue, final V newValue) {
        lock.writeLock().lock();
        try {
            final boolean changed = delegate.replace(key, oldValue, newValue);
            if (changed) {
                refreshFastIterable();
            }
            return changed;
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public V replace(final K key, final V value) {
        lock.writeLock().lock();
        try {
            final V oldValue = delegate.replace(key, value);
            refreshFastIterable();
            return oldValue;
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public void replaceAll(final BiFunction<? super K, ? super V, ? extends V> function) {
        lock.writeLock().lock();
        try {
            delegate.replaceAll(function);
            refreshFastIterable();
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
public V computeIfAbsent(final K key, final Function<? super K, ? extends V> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final V oldValue;
        lock.readLock().lock();
        try {
            oldValue = delegate.get(key);
        } finally {
            lock.readLock().unlock();
        }
        if (oldValue != null) {
            return oldValue;
        }
        //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
        final V newValue = mappingFunction.apply(key);
        if (newValue == null) {
            return null;
        }
        lock.writeLock().lock();
        try {
            final V current = delegate.get(key);
            if (current != null) {
                return current;
            }
            delegate.put(key, newValue);
            refreshFastIterable();
            return newValue;
        } finally {
            lock.writeLock().unlock();
        }
    }


    @Override
public V computeIfPresent(final K key, final BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        while (true) {
            final V oldValue;
        lock.readLock().lock();
            try {
                oldValue = delegate.get(key);
            } finally {
                lock.readLock().unlock();
            }
            if (oldValue == null) {
                return null;
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final V newValue = remappingFunction.apply(key, oldValue);
        lock.writeLock().lock();
            try {
                final V current = delegate.get(key);
                if (current == null || !java.util.Objects.equals(oldValue, current)) {
                    continue;
                }
                if (newValue == null) {
                    delegate.remove(key);
                    refreshFastIterable();
                    return null;
                }
                delegate.put(key, newValue);
                refreshFastIterable();
                return newValue;
            } finally {
                lock.writeLock().unlock();
            }
        }
    }


    @Override
public V compute(final K key, final BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        while (true) {
            final V oldValue;
        lock.readLock().lock();
            try {
                oldValue = delegate.get(key);
            } finally {
                lock.readLock().unlock();
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final V newValue = remappingFunction.apply(key, oldValue);
        lock.writeLock().lock();
            try {
                if (!java.util.Objects.equals(oldValue, delegate.get(key))) {
                    continue;
                }
                if (newValue == null) {
                    if (oldValue != null) {
                        delegate.remove(key);
                        refreshFastIterable();
                    }
                    return null;
                }
                delegate.put(key, newValue);
                refreshFastIterable();
                return newValue;
            } finally {
                lock.writeLock().unlock();
            }
        }
    }


    @Override
public V merge(final K key, final V value, final BiFunction<? super V, ? super V, ? extends V> remappingFunction) {
        java.util.Objects.requireNonNull(value);
        java.util.Objects.requireNonNull(remappingFunction);
        while (true) {
            final V oldValue;
        lock.readLock().lock();
            try {
                oldValue = delegate.get(key);
            } finally {
                lock.readLock().unlock();
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final V newValue = oldValue != null ? remappingFunction.apply(oldValue, value) : value;
        lock.writeLock().lock();
            try {
                if (!java.util.Objects.equals(oldValue, delegate.get(key))) {
                    continue;
                }
                if (oldValue != null && newValue == null) {
                    delegate.remove(key);
                    refreshFastIterable();
                    return null;
                }
                delegate.put(key, newValue);
                refreshFastIterable();
                return newValue;
            } finally {
                lock.writeLock().unlock();
            }
        }
    }


    /**
     * protected so it can be used inside addToFastIterable to refresh instead if desired by overriding
     */
    protected void refreshFastIterable() {
        fastIterable = null;
        entryArray = null;
        keyArray = null;
        valueArray = null;
    }

    @Override
    public boolean remove(final Object key, final Object value) {
        lock.writeLock().lock();
        try {
            final boolean removed = delegate.remove(key, value);
            if (removed) {
                refreshFastIterable();
            }
            return removed;
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public Collection<V> values() {
        return values;
    }

    @Override
    public V[] asValueArray(final V[] emptyArray) {
        lock.readLock().lock();
        try {
            final V[] valueArrayCopy = valueArray;
            if (valueArrayCopy != null) {
                return valueArrayCopy;
            }
        } finally {
            lock.readLock().unlock();
        }
        lock.writeLock().lock();
        try {
            if (valueArray == null) {
                if (values.isEmpty()) {
                    assert emptyArray.length == 0 : "emptyArray.length needs to be 0: " + emptyArray.length;
                    valueArray = emptyArray;
                } else {
                    valueArray = onValueArrayCreated(values.toArray(emptyArray));
                }
            }
            return valueArray;
        } finally {
            lock.writeLock().unlock();
        }
    }

    protected V[] onValueArrayCreated(final V[] array) {
        return array;
    }

    @Override
    public Set<K> keySet() {
        return keySet;
    }

    @Override
    public K[] asKeyArray(final K[] emptyArray) {
        lock.readLock().lock();
        try {
            final K[] keyArrayCopy = keyArray;
            if (keyArrayCopy != null) {
                return keyArrayCopy;
            }
        } finally {
            lock.readLock().unlock();
        }
        lock.writeLock().lock();
        try {
            if (keyArray == null) {
                if (keySet.isEmpty()) {
                    assert emptyArray.length == 0 : "emptyArray.length needs to be 0: " + emptyArray.length;
                    keyArray = emptyArray;
                } else {
                    keyArray = onKeyArrayCreated(keySet.toArray(emptyArray));
                }
            }
            return keyArray;
        } finally {
            lock.writeLock().unlock();
        }
    }

    protected K[] onKeyArrayCreated(final K[] array) {
        return array;
    }

    @Override
    public Set<Entry<K, V>> entrySet() {
        return entrySet;
    }

    @SuppressWarnings("unchecked")
    @Override
    public Entry<K, V>[] asEntryArray() {
        lock.readLock().lock();
        try {
            final Entry<K, V>[] entryArrayCopy = entryArray;
            if (entryArrayCopy != null) {
                return entryArrayCopy;
            }
        } finally {
            lock.readLock().unlock();
        }
        lock.writeLock().lock();
        try {
            if (entryArray == null) {
                if (entrySet.isEmpty()) {
                    entryArray = Collections.EMPTY_ENTRY_ARRAY;
                } else {
                    final Entry<K, V>[] array = entrySet.toArray(Collections.EMPTY_ENTRY_ARRAY);
                    for (int i = 0; i < array.length; i++) {
                        final Entry<K, V> e = array[i];
                        //koloboke and other maps reuse/reset its entries, thus we have to make a safe copy
                        array[i] = ImmutableEntry.of(e.getKey(), e.getValue());
                    }
                    entryArray = onEntryArrayCreated(array);
                }
            }
            return entryArray;
        } finally {
            lock.writeLock().unlock();
        }
    }

    protected Entry<K, V>[] onEntryArrayCreated(final Entry<K, V>[] array) {
        return array;
    }

    @Override
    public boolean isEmpty() {
        lock.readLock().lock();
        try {
            return delegate.isEmpty();
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public int size() {
        lock.readLock().lock();
        try {
            return delegate.size();
        } finally {
            lock.readLock().unlock();
        }
    }

    private UnsupportedOperationException newUnmodifiableException() {
        return APrimitiveConcurrentMap.newUnmodifiableException();
    }

    @Override
    public boolean containsKey(final Object key) {
        lock.readLock().lock();
        try {
            return delegate.containsKey(key);
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public boolean containsValue(final Object value) {
        lock.readLock().lock();
        try {
            return delegate.containsValue(value);
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public V get(final Object key) {
        lock.readLock().lock();
        try {
            return delegate.get(key);
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public void putAll(final Map<? extends K, ? extends V> m) {
        lock.writeLock().lock();
        try {
            delegate.putAll(m);
            refreshFastIterable();
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public String toString() {
        lock.readLock().lock();
        try {
            return delegate.toString();
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public int hashCode() {
        lock.readLock().lock();
        try {
            return delegate.hashCode();
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public boolean equals(final Object obj) {
        if (obj == this) {
            return true;
        }
        lock.readLock().lock();
        try {
            return delegate.equals(obj);
        } finally {
            lock.readLock().unlock();
        }
    }

    private final class ValuesCollection implements Collection<V>, Serializable {
        @Override
        public int size() {
            return AReadWriteLockedFastIterableDelegateMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return AReadWriteLockedFastIterableDelegateMap.this.isEmpty();
        }

        @Override
        public boolean contains(final Object o) {
            lock.readLock().lock();
            try {
                return delegate.containsValue(o);
            } finally {
                lock.readLock().unlock();
            }
        }

        @Override
        public Iterator<V> iterator() {
            final Iterator<Entry<K, V>> iterator = entrySet.iterator();
            return new Iterator<V>() {
                @Override
                public boolean hasNext() {
                    return iterator.hasNext();
                }

                @Override
                public V next() {
                    return iterator.next().getValue();
                }

            };
        }

        @Override
        public Object[] toArray() {
            lock.readLock().lock();
            try {
                return delegate.values().toArray();
            } finally {
                lock.readLock().unlock();
            }
        }

        @Override
        public <T> T[] toArray(final T[] a) {
            lock.readLock().lock();
            try {
                return delegate.values().toArray(a);
            } finally {
                lock.readLock().unlock();
            }
        }

        @Override
        public boolean add(final V e) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean remove(final Object o) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean containsAll(final Collection<?> c) {
            lock.readLock().lock();
            try {
                return delegate.values().containsAll(c);
            } finally {
                lock.readLock().unlock();
            }
        }

        @Override
        public boolean addAll(final Collection<? extends V> c) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean retainAll(final Collection<?> c) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean removeAll(final Collection<?> c) {
            throw newUnmodifiableException();
        }

        @Override
        public void clear() {
            throw newUnmodifiableException();
        }

        @Override
        public int hashCode() {
            lock.readLock().lock();
            try {
                return delegate.values().hashCode();
            } finally {
                lock.readLock().unlock();
            }
        }

        @Override
        public boolean equals(final Object obj) {
            if (obj == this) {
                return true;
            }
            lock.readLock().lock();
            try {
                return delegate.values().equals(obj);
            } finally {
                lock.readLock().unlock();
            }
        }
    }

    private final class KeySet implements Set<K>, Serializable {
        @Override
        public int size() {
            return AReadWriteLockedFastIterableDelegateMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return AReadWriteLockedFastIterableDelegateMap.this.isEmpty();
        }

        @Override
        public boolean contains(final Object o) {
            lock.readLock().lock();
            try {
                return delegate.containsKey(o);
            } finally {
                lock.readLock().unlock();
            }
        }

        @Override
        public Iterator<K> iterator() {
            final Iterator<Entry<K, V>> iterator = entrySet.iterator();
            return new Iterator<K>() {
                @Override
                public boolean hasNext() {
                    return iterator.hasNext();
                }

                @Override
                public K next() {
                    return iterator.next().getKey();
                }
            };
        }

        @Override
        public Object[] toArray() {
            lock.readLock().lock();
            try {
                return delegate.keySet().toArray();
            } finally {
                lock.readLock().unlock();
            }
        }

        @Override
        public <T> T[] toArray(final T[] a) {
            lock.readLock().lock();
            try {
                return delegate.keySet().toArray(a);
            } finally {
                lock.readLock().unlock();
            }
        }

        @Override
        public boolean add(final K e) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean remove(final Object o) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean containsAll(final Collection<?> c) {
            lock.readLock().lock();
            try {
                return delegate.keySet().containsAll(c);
            } finally {
                lock.readLock().unlock();
            }
        }

        @Override
        public boolean addAll(final Collection<? extends K> c) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean retainAll(final Collection<?> c) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean removeAll(final Collection<?> c) {
            throw newUnmodifiableException();
        }

        @Override
        public void clear() {
            throw newUnmodifiableException();
        }

        @Override
        public int hashCode() {
            lock.readLock().lock();
            try {
                return delegate.keySet().hashCode();
            } finally {
                lock.readLock().unlock();
            }
        }

        @Override
        public boolean equals(final Object obj) {
            if (obj == this) {
                return true;
            }
            lock.readLock().lock();
            try {
                return delegate.keySet().equals(obj);
            } finally {
                lock.readLock().unlock();
            }
        }
    }

    private final class EntrySet implements Set<Entry<K, V>>, Serializable {
        @Override
        public int size() {
            return AReadWriteLockedFastIterableDelegateMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return AReadWriteLockedFastIterableDelegateMap.this.isEmpty();
        }

        @Override
        public boolean contains(final Object o) {
            lock.readLock().lock();
            try {
                return delegate.entrySet().contains(o);
            } finally {
                lock.readLock().unlock();
            }
        }

        @SuppressWarnings({ "rawtypes", "unchecked" })
        @Override
        public Iterator<Entry<K, V>> iterator() {
            lock.readLock().lock();
            try {
                final Entry<K, V>[] entryArrayCopy = entryArray;
                if (entryArrayCopy != null) {
                    return new ArrayCloseableIterator<>(entryArrayCopy);
                }
                final NodeBufferingIterator<NodeImmutableEntry<K, V>> fastIterableCopy = fastIterable;
                if (fastIterableCopy != null) {
                    return (Iterator) fastIterableCopy.iterator();
                }
            } finally {
                lock.readLock().unlock();
            }
            lock.writeLock().lock();
            try {
                final Entry<K, V>[] entryArrayCopy = entryArray;
                if (entryArrayCopy != null) {
                    return new ArrayCloseableIterator<>(entryArrayCopy);
                }
                if (fastIterable == null) {
                    fastIterable = new NodeBufferingIterator<NodeImmutableEntry<K, V>>();
                    for (final Entry<K, V> e : delegate.entrySet()) {
                        //koloboke and other maps reuse/reset its entries, thus we have to make a safe copy
                        fastIterable.add(NodeImmutableEntry.of(e.getKey(), e.getValue()));
                    }
                }
                return (Iterator) fastIterable.iterator();
            } finally {
                lock.writeLock().unlock();
            }
        }

        @Override
        public Object[] toArray() {
            lock.readLock().lock();
            try {
                return delegate.entrySet().toArray();
            } finally {
                lock.readLock().unlock();
            }
        }

        @Override
        public <T> T[] toArray(final T[] a) {
            lock.readLock().lock();
            try {
                return delegate.entrySet().toArray(a);
            } finally {
                lock.readLock().unlock();
            }
        }

        @Override
        public boolean add(final Entry<K, V> e) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean remove(final Object o) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean containsAll(final Collection<?> c) {
            lock.readLock().lock();
            try {
                return delegate.entrySet().containsAll(c);
            } finally {
                lock.readLock().unlock();
            }
        }

        @Override
        public boolean addAll(final Collection<? extends Entry<K, V>> c) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean retainAll(final Collection<?> c) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean removeAll(final Collection<?> c) {
            throw newUnmodifiableException();
        }

        @Override
        public void clear() {
            throw newUnmodifiableException();
        }

        @Override
        public int hashCode() {
            lock.readLock().lock();
            try {
                return delegate.entrySet().hashCode();
            } finally {
                lock.readLock().unlock();
            }
        }

        @Override
        public boolean equals(final Object obj) {
            if (obj == this) {
                return true;
            }
            lock.readLock().lock();
            try {
                return delegate.entrySet().equals(obj);
            } finally {
                lock.readLock().unlock();
            }
        }
    }

}
