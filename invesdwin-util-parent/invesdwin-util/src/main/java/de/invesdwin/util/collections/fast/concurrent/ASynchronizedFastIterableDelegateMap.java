package de.invesdwin.util.collections.fast.concurrent;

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

/**
 * Boosts the iteration speed over the values by keeping a fast iterator instance that only gets modified when changes
 * to the map occur.
 * 
 * The iterator returned from this map is also suitable for concurrent modification during iteration.
 */
@ThreadSafe
public abstract class ASynchronizedFastIterableDelegateMap<K, V> implements IFastIterableMap<K, V> {

    //arraylist wins in raw iterator speed compared to bufferingIterator since no remove is needed, though we need protection against concurrent modification
    @GuardedBy("none: volatile snapshot published after refresh")
    protected transient volatile NodeBufferingIterator<NodeImmutableEntry<K, V>> fastIterable;
    @GuardedBy("none: volatile snapshot published after refresh")
    protected transient volatile Entry<K, V>[] entryArray;
    @GuardedBy("none: volatile snapshot published after refresh")
    protected transient volatile K[] keyArray;
    @GuardedBy("none: volatile snapshot published after refresh")
    protected transient volatile V[] valueArray;
    @GuardedBy("this")
    protected final Map<K, V> delegate;
    private final Set<Entry<K, V>> entrySet = new EntrySet();
    private final Set<K> keySet = new KeySet();
    private final Collection<V> values = new ValuesCollection();

    protected ASynchronizedFastIterableDelegateMap(final Map<K, V> delegate) {
        this.delegate = delegate;
        refreshFastIterable();
    }

    public ASynchronizedFastIterableDelegateMap() {
        this.delegate = newDelegate();
        refreshFastIterable();
    }

    protected abstract Map<K, V> newDelegate();

    @Override
    public synchronized V put(final K key, final V value) {
        final V prev = delegate.put(key, value);
        if (prev == null) {
            addToFastIterable(key, value);
        } else if (prev != value) {
            refreshFastIterable();
        }
        return prev;
    }

    @Override
    public synchronized V putIfAbsent(final K key, final V value) {
        final V prev = delegate.putIfAbsent(key, value);
        if (prev == null) {
            addToFastIterable(key, value);
        } else if (prev != value) {
            refreshFastIterable();
        }
        return prev;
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
    public synchronized void clear() {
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
    }

    @Override
    public synchronized V remove(final Object key) {
        final V removed = delegate.remove(key);
        if (removed != null) {
            refreshFastIterable();
        }
        return removed;
    }

    @Override
    public synchronized boolean replace(final K key, final V oldValue, final V newValue) {
        final boolean changed = delegate.replace(key, oldValue, newValue);
        if (changed) {
            refreshFastIterable();
        }
        return changed;
    }

    @Override
    public synchronized V replace(final K key, final V value) {
        final V oldValue = delegate.replace(key, value);
        refreshFastIterable();
        return oldValue;
    }

    @Override
    public synchronized void replaceAll(final BiFunction<? super K, ? super V, ? extends V> function) {
        delegate.replaceAll(function);
        refreshFastIterable();
    }

    @Override
public synchronized V computeIfAbsent(final K key, final Function<? super K, ? extends V> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final V oldValue;
        synchronized (this) {
            oldValue = delegate.get(key);
        }
        if (oldValue != null) {
            return oldValue;
        }
        //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
        final V newValue = mappingFunction.apply(key);
        if (newValue == null) {
            return null;
        }
        synchronized (this) {
            final V current = delegate.get(key);
            if (current != null) {
                return current;
            }
            delegate.put(key, newValue);
            refreshFastIterable();
            return newValue;
        }
    }


    @Override
public synchronized V computeIfPresent(final K key, final BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        while (true) {
            final V oldValue;
            synchronized (this) {
                oldValue = delegate.get(key);
            }
            if (oldValue == null) {
                return null;
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final V newValue = remappingFunction.apply(key, oldValue);
            synchronized (this) {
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
            }
        }
    }


    @Override
public synchronized V compute(final K key, final BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        while (true) {
            final V oldValue;
            synchronized (this) {
                oldValue = delegate.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final V newValue = remappingFunction.apply(key, oldValue);
            synchronized (this) {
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
            }
        }
    }


    @Override
public synchronized V merge(final K key, final V value, final BiFunction<? super V, ? super V, ? extends V> remappingFunction) {
        java.util.Objects.requireNonNull(value);
        java.util.Objects.requireNonNull(remappingFunction);
        while (true) {
            final V oldValue;
            synchronized (this) {
                oldValue = delegate.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final V newValue = oldValue != null ? remappingFunction.apply(oldValue, value) : value;
            synchronized (this) {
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
    public synchronized boolean remove(final Object key, final Object value) {
        final boolean removed = delegate.remove(key, value);
        if (removed) {
            refreshFastIterable();
        }
        return removed;
    }

    @Override
    public Collection<V> values() {
        return values;
    }

    @Override
    public V[] asValueArray(final V[] emptyArray) {
        final V[] arrayCopy = valueArray;
        if (arrayCopy != null) {
            return arrayCopy;
        }
        synchronized (this) {
            if (valueArray == null) {
                if (values.isEmpty()) {
                    assert emptyArray.length == 0 : "emptyArray.length needs to be 0: " + emptyArray.length;
                    valueArray = emptyArray;
                } else {
                    valueArray = onValueArrayCreated(values.toArray(emptyArray));
                }
            }
            return valueArray;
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
        final K[] arrayCopy = keyArray;
        if (arrayCopy != null) {
            return arrayCopy;
        }
        synchronized (this) {
            if (keyArray == null) {
                if (keySet.isEmpty()) {
                    assert emptyArray.length == 0 : "emptyArray.length needs to be 0: " + emptyArray.length;
                    keyArray = emptyArray;
                } else {
                    keyArray = onKeyArrayCreated(keySet.toArray(emptyArray));
                }
            }
            return keyArray;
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
        final Entry<K, V>[] arrayCopy = entryArray;
        if (arrayCopy != null) {
            return arrayCopy;
        }
        synchronized (this) {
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
        }
    }

    protected Entry<K, V>[] onEntryArrayCreated(final Entry<K, V>[] array) {
        return array;
    }

    @Override
    public boolean isEmpty() {
        final Entry<K, V>[] entryArrayCopy = entryArray;
        if (entryArrayCopy != null) {
            return entryArrayCopy.length == 0;
        }
        final K[] keyArrayCopy = keyArray;
        if (keyArrayCopy != null) {
            return keyArrayCopy.length == 0;
        }
        final V[] valueArrayCopy = valueArray;
        if (valueArrayCopy != null) {
            return valueArrayCopy.length == 0;
        }
        synchronized (this) {
            return delegate.isEmpty();
        }
    }

    @Override
    public synchronized int size() {
        return delegate.size();
    }

    private UnsupportedOperationException newUnmodifiableException() {
        return APrimitiveConcurrentMap.newUnmodifiableException();
    }

    @Override
    public synchronized boolean containsKey(final Object key) {
        return delegate.containsKey(key);
    }

    @Override
    public synchronized boolean containsValue(final Object value) {
        return delegate.containsValue(value);
    }

    @Override
    public synchronized V get(final Object key) {
        return delegate.get(key);
    }

    @Override
    public synchronized void putAll(final Map<? extends K, ? extends V> m) {
        delegate.putAll(m);
        refreshFastIterable();
    }

    @Override
    public synchronized String toString() {
        return delegate.toString();
    }

    @Override
    public synchronized int hashCode() {
        return delegate.hashCode();
    }

    @Override
    public boolean equals(final Object obj) {
        if (obj == this) {
            return true;
        }
        synchronized (this) {
            return delegate.equals(obj);
        }
    }

    protected synchronized Object[] valuesToArray() {
        return delegate.values().toArray();
    }

    protected synchronized <T> T[] valuesToArray(final T[] a) {
        return delegate.values().toArray(a);
    }

    protected synchronized boolean valuesContainsAll(final Collection<?> c) {
        return delegate.values().containsAll(c);
    }

    protected synchronized int valuesHashCode() {
        return delegate.values().hashCode();
    }

    protected synchronized boolean valuesEquals(final Object o) {
        return delegate.values().equals(o);
    }

    protected synchronized Object[] keysToArray() {
        return delegate.keySet().toArray();
    }

    protected synchronized <T> T[] keysToArray(final T[] a) {
        return delegate.keySet().toArray(a);
    }

    protected synchronized boolean keysContainsAll(final Collection<?> c) {
        return delegate.keySet().containsAll(c);
    }

    protected synchronized int keysHashCode() {
        return delegate.keySet().hashCode();
    }

    protected synchronized boolean keysEquals(final Object o) {
        return delegate.keySet().equals(o);
    }

    protected synchronized boolean entriesContains(final Object o) {
        return delegate.entrySet().contains(o);
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    protected synchronized Iterator<Entry<K, V>> newEntryIterator() {
        final Entry<K, V>[] entryArrayCopy = entryArray;
        if (entryArrayCopy != null) {
            return new ArrayCloseableIterator<>(entryArrayCopy);
        }
        if (fastIterable == null) {
            fastIterable = new NodeBufferingIterator<NodeImmutableEntry<K, V>>();
            for (final Entry<K, V> e : delegate.entrySet()) {
                //koloboke and other maps reuse/reset their entries, thus we have to make a safe copy
                fastIterable.add(NodeImmutableEntry.of(e.getKey(), e.getValue()));
            }
        }
        return (Iterator) fastIterable.iterator();
    }

    protected synchronized Object[] entriesToArray() {
        return delegate.entrySet().toArray();
    }

    protected synchronized <T> T[] entriesToArray(final T[] a) {
        return delegate.entrySet().toArray(a);
    }

    protected synchronized boolean entriesContainsAll(final Collection<?> c) {
        return delegate.entrySet().containsAll(c);
    }

    protected synchronized int entriesHashCode() {
        return delegate.entrySet().hashCode();
    }

    protected synchronized boolean entriesEquals(final Object o) {
        return delegate.entrySet().equals(o);
    }

    private final class ValuesCollection implements Collection<V>, Serializable {
        @Override
        public int size() {
            return ASynchronizedFastIterableDelegateMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ASynchronizedFastIterableDelegateMap.this.isEmpty();
        }

        @Override
        public boolean contains(final Object o) {
            return ASynchronizedFastIterableDelegateMap.this.containsValue(o);
        }

        @Override
        public Iterator<V> iterator() {
            final Iterator<Entry<K, V>> iterator = entrySet().iterator();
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
            return ASynchronizedFastIterableDelegateMap.this.valuesToArray();
        }

        @Override
        public <T> T[] toArray(final T[] a) {
            return ASynchronizedFastIterableDelegateMap.this.valuesToArray(a);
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
            return ASynchronizedFastIterableDelegateMap.this.valuesContainsAll(c);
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
            return ASynchronizedFastIterableDelegateMap.this.valuesHashCode();
        }

        @Override
        public boolean equals(final Object o) {
            if (o == this) {
                return true;
            }
            return ASynchronizedFastIterableDelegateMap.this.valuesEquals(o);
        }
    }

    private final class KeySet implements Set<K>, Serializable {
        @Override
        public int size() {
            return ASynchronizedFastIterableDelegateMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ASynchronizedFastIterableDelegateMap.this.isEmpty();
        }

        @Override
        public boolean contains(final Object o) {
            return ASynchronizedFastIterableDelegateMap.this.containsKey(o);
        }

        @Override
        public Iterator<K> iterator() {
            final Iterator<Entry<K, V>> iterator = entrySet().iterator();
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
            return ASynchronizedFastIterableDelegateMap.this.keysToArray();
        }

        @Override
        public <T> T[] toArray(final T[] a) {
            return ASynchronizedFastIterableDelegateMap.this.keysToArray(a);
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
            return ASynchronizedFastIterableDelegateMap.this.keysContainsAll(c);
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
            return ASynchronizedFastIterableDelegateMap.this.keysHashCode();
        }

        @Override
        public boolean equals(final Object o) {
            if (o == this) {
                return true;
            }
            return ASynchronizedFastIterableDelegateMap.this.keysEquals(o);
        }
    }

    private final class EntrySet implements Set<Entry<K, V>>, Serializable {
        @Override
        public int size() {
            return ASynchronizedFastIterableDelegateMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ASynchronizedFastIterableDelegateMap.this.isEmpty();
        }

        @Override
        public boolean contains(final Object o) {
            return ASynchronizedFastIterableDelegateMap.this.entriesContains(o);
        }

        @Override
        public Iterator<Entry<K, V>> iterator() {
            return ASynchronizedFastIterableDelegateMap.this.newEntryIterator();
        }

        @Override
        public Object[] toArray() {
            return ASynchronizedFastIterableDelegateMap.this.entriesToArray();
        }

        @Override
        public <T> T[] toArray(final T[] a) {
            return ASynchronizedFastIterableDelegateMap.this.entriesToArray(a);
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
            return ASynchronizedFastIterableDelegateMap.this.entriesContainsAll(c);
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
            return ASynchronizedFastIterableDelegateMap.this.entriesHashCode();
        }

        @Override
        public boolean equals(final Object o) {
            if (o == this) {
                return true;
            }
            return ASynchronizedFastIterableDelegateMap.this.entriesEquals(o);
        }
    }

}
