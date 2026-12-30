package de.invesdwin.util.collections.fast.concurrent;

import java.io.Serializable;
import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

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
    @GuardedBy("this")
    private transient NodeBufferingIterator<NodeImmutableEntry<K, V>> fastIterable;
    @GuardedBy("none: volatile snapshot published after refresh")
    private transient volatile Entry<K, V>[] entryArray;
    @GuardedBy("none: volatile snapshot published after refresh")
    private transient volatile K[] keyArray;
    @GuardedBy("none: volatile snapshot published after refresh")
    private transient volatile V[] valueArray;
    @GuardedBy("this")
    private final Map<K, V> delegate;
    private final boolean concurrentDelegate;
    private final Set<Entry<K, V>> entrySet = new EntrySet();
    private final Set<K> keySet = new KeySet();
    private final Collection<V> values = new ValuesCollection();

    protected ASynchronizedFastIterableDelegateMap(final Map<K, V> delegate) {
        this(delegate, false);
    }

    protected ASynchronizedFastIterableDelegateMap(final Map<K, V> delegate, final boolean concurrentDelegate) {
        this.delegate = delegate;
        this.concurrentDelegate = concurrentDelegate;
        refreshFastIterable();
    }

    public ASynchronizedFastIterableDelegateMap() {
        this.delegate = newDelegate();
        this.concurrentDelegate = false;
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
        if (entryArray != null) {
            return entryArray.length == 0;
        } else if (keyArray != null) {
            return keyArray.length == 0;
        } else if (valueArray != null) {
            return valueArray.length == 0;
        }
        if (concurrentDelegate) {
            return delegate.isEmpty();
        }
        synchronized (this) {
            return delegate.isEmpty();
        }
    }

    @Override
    public int size() {
        if (concurrentDelegate) {
            return delegate.size();
        }
        synchronized (this) {
            return delegate.size();
        }
    }

    private UnsupportedOperationException newUnmodifiableException() {
        return APrimitiveConcurrentMap.newUnmodifiableException();
    }

    @Override
    public boolean containsKey(final Object key) {
        if (concurrentDelegate) {
            return delegate.containsKey(key);
        }
        synchronized (this) {
            return delegate.containsKey(key);
        }
    }

    @Override
    public boolean containsValue(final Object value) {
        if (concurrentDelegate) {
            return delegate.containsValue(value);
        }
        synchronized (this) {
            return delegate.containsValue(value);
        }
    }

    @Override
    public V get(final Object key) {
        if (concurrentDelegate) {
            return delegate.get(key);
        }
        synchronized (this) {
            return delegate.get(key);
        }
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
            synchronized (ASynchronizedFastIterableDelegateMap.this) {
                return delegate.containsValue(o);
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
            synchronized (ASynchronizedFastIterableDelegateMap.this) {
                return delegate.values().toArray();
            }
        }

        @Override
        public <T> T[] toArray(final T[] a) {
            synchronized (ASynchronizedFastIterableDelegateMap.this) {
                return delegate.values().toArray(a);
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
            synchronized (ASynchronizedFastIterableDelegateMap.this) {
                return delegate.values().containsAll(c);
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
            synchronized (ASynchronizedFastIterableDelegateMap.this) {
                return delegate.values().hashCode();
            }
        }

        @Override
        public boolean equals(final Object o) {
            if (o == this) {
                return true;
            }
            synchronized (ASynchronizedFastIterableDelegateMap.this) {
                return delegate.values().equals(o);
            }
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
            synchronized (ASynchronizedFastIterableDelegateMap.this) {
                return delegate.containsKey(o);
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
            synchronized (ASynchronizedFastIterableDelegateMap.this) {
                return delegate.keySet().toArray();
            }
        }

        @Override
        public <T> T[] toArray(final T[] a) {
            synchronized (ASynchronizedFastIterableDelegateMap.this) {
                return delegate.keySet().toArray(a);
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
            synchronized (ASynchronizedFastIterableDelegateMap.this) {
                return delegate.keySet().containsAll(c);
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
            synchronized (ASynchronizedFastIterableDelegateMap.this) {
                return delegate.keySet().hashCode();
            }
        }

        @Override
        public boolean equals(final Object o) {
            if (o == this) {
                return true;
            }
            synchronized (ASynchronizedFastIterableDelegateMap.this) {
                return delegate.keySet().equals(o);
            }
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
            synchronized (ASynchronizedFastIterableDelegateMap.this) {
                return delegate.entrySet().contains(o);
            }
        }

        @SuppressWarnings({ "unchecked", "rawtypes" })
        @Override
        public Iterator<Entry<K, V>> iterator() {
            synchronized (ASynchronizedFastIterableDelegateMap.this) {
                if (entryArray != null) {
                    return new ArrayCloseableIterator<>(entryArray);
                }
                if (fastIterable == null) {
                    fastIterable = new NodeBufferingIterator<NodeImmutableEntry<K, V>>();
                    for (final Entry<K, V> e : delegate.entrySet()) {
                        //koloboke and other maps reuse/reset its entries, thus we have to make a safe copy
                        fastIterable.add(NodeImmutableEntry.of(e.getKey(), e.getValue()));
                    }
                }
                return (Iterator) fastIterable.iterator();
            }
        }

        @Override
        public Object[] toArray() {
            synchronized (ASynchronizedFastIterableDelegateMap.this) {
                return delegate.entrySet().toArray();
            }
        }

        @Override
        public <T> T[] toArray(final T[] a) {
            synchronized (ASynchronizedFastIterableDelegateMap.this) {
                return delegate.entrySet().toArray(a);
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
            synchronized (ASynchronizedFastIterableDelegateMap.this) {
                return delegate.entrySet().containsAll(c);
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
            synchronized (ASynchronizedFastIterableDelegateMap.this) {
                return delegate.entrySet().hashCode();
            }
        }

        @Override
        public boolean equals(final Object o) {
            if (o == this) {
                return true;
            }
            synchronized (ASynchronizedFastIterableDelegateMap.this) {
                return delegate.entrySet().equals(o);
            }
        }
    }

}
