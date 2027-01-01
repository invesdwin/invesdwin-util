package de.invesdwin.util.collections.fast;

import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.bean.tuple.ImmutableEntry;
import de.invesdwin.util.bean.tuple.NodeImmutableEntry;
import de.invesdwin.util.collections.Collections;
import de.invesdwin.util.collections.iterable.buffer.NodeBufferingIterator;
import de.invesdwin.util.collections.iterable.collection.ArrayCloseableIterator;
import de.invesdwin.util.collections.primitive.APrimitiveConcurrentMap;

/**
 * Boosts the iteration speed over the values by keeping a fast iterator instance that only gets modified when changes
 * to the map occur.
 * 
 * The iterator returned from this map is also suitable for concurrent modification during iteration.
 */
@NotThreadSafe
public abstract class AFastIterableDelegateMap<K, V> implements IFastIterableMap<K, V> {

    private transient NodeBufferingIterator<NodeImmutableEntry<K, V>> fastIterable;
    private transient Entry<K, V>[] entryArray;
    private transient K[] keyArray;
    private transient V[] valueArray;
    private final Map<K, V> delegate;
    private final Set<Entry<K, V>> entrySet = new EntrySet();
    private final Set<K> keySet = new KeySet();
    private final Collection<V> values = new ValuesCollection();

    protected AFastIterableDelegateMap(final Map<K, V> delegate) {
        this.delegate = delegate;
        refreshFastIterable();
    }

    public AFastIterableDelegateMap() {
        this.delegate = newDelegate();
        refreshFastIterable();
    }

    protected abstract Map<K, V> newDelegate();

    @Override
    public V put(final K key, final V value) {
        final V prev = delegate.put(key, value);
        if (prev == null) {
            addToFastIterable(key, value);
        } else if (prev != value) {
            refreshFastIterable();
        }
        return prev;
    }

    @Override
    public V putIfAbsent(final K key, final V value) {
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
    public void clear() {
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
    public V remove(final Object key) {
        final V removed = delegate.remove(key);
        if (removed != null) {
            refreshFastIterable();
        }
        return removed;
    }

    @Override
    public boolean replace(final K key, final V oldValue, final V newValue) {
        final boolean changed = delegate.replace(key, oldValue, newValue);
        if (changed) {
            refreshFastIterable();
        }
        return changed;
    }

    @Override
    public V replace(final K key, final V value) {
        final V oldValue = delegate.replace(key, value);
        refreshFastIterable();
        return oldValue;
    }

    @Override
    public void replaceAll(final BiFunction<? super K, ? super V, ? extends V> function) {
        delegate.replaceAll(function);
        refreshFastIterable();
    }

    @Override
    public V computeIfAbsent(final K key, final Function<? super K, ? extends V> mappingFunction) {
        final V newValue = delegate.computeIfAbsent(key, mappingFunction);
        refreshFastIterable();
        return newValue;
    }

    @Override
    public V computeIfPresent(final K key, final BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
        final V newValue = delegate.computeIfPresent(key, remappingFunction);
        refreshFastIterable();
        return newValue;
    }

    @Override
    public V compute(final K key, final BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
        final V newValue = delegate.compute(key, remappingFunction);
        refreshFastIterable();
        return newValue;
    }

    @Override
    public V merge(final K key, final V value, final BiFunction<? super V, ? super V, ? extends V> remappingFunction) {
        final V newValue = delegate.merge(key, value, remappingFunction);
        refreshFastIterable();
        return newValue;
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

    protected V[] onValueArrayCreated(final V[] array) {
        return array;
    }

    @Override
    public Set<K> keySet() {
        return keySet;
    }

    @Override
    public K[] asKeyArray(final K[] emptyArray) {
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

    protected K[] onKeyArrayCreated(final K[] array) {
        return array;
    }

    @Override
    public Set<Entry<K, V>> entrySet() {
        return entrySet;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Entry<K, V>[] asEntryArray() {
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

    protected Entry<K, V>[] onEntryArrayCreated(final Entry<K, V>[] array) {
        return array;
    }

    @Override
    public boolean isEmpty() {
        return delegate.isEmpty();
    }

    @Override
    public int size() {
        return delegate.size();
    }

    private UnsupportedOperationException newUnmodifiableException() {
        return APrimitiveConcurrentMap.newUnmodifiableException();
    }

    @Override
    public boolean containsKey(final Object key) {
        return delegate.containsKey(key);
    }

    @Override
    public boolean containsValue(final Object value) {
        return delegate.containsValue(value);
    }

    @Override
    public V get(final Object key) {
        return delegate.get(key);
    }

    @Override
    public void putAll(final Map<? extends K, ? extends V> m) {
        delegate.putAll(m);
        refreshFastIterable();
    }

    @Override
    public String toString() {
        return delegate.toString();
    }

    @Override
    public int hashCode() {
        return delegate.hashCode();
    }

    @Override
    public boolean equals(final Object obj) {
        if (obj == this) {
            return true;
        }
        return delegate.equals(obj);
    }

    private final class ValuesCollection implements Collection<V> {
        @Override
        public int size() {
            return AFastIterableDelegateMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return AFastIterableDelegateMap.this.isEmpty();
        }

        @Override
        public boolean contains(final Object o) {
            return delegate.containsValue(o);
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
            return delegate.values().toArray();
        }

        @Override
        public <T> T[] toArray(final T[] a) {
            return delegate.values().toArray(a);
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
            return delegate.values().containsAll(c);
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
            return delegate.values().hashCode();
        }

        @Override
        public boolean equals(final Object o) {
            if (o == this) {
                return true;
            }
            return delegate.values().equals(o);
        }
    }

    private final class KeySet implements Set<K> {
        @Override
        public int size() {
            return AFastIterableDelegateMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return AFastIterableDelegateMap.this.isEmpty();
        }

        @Override
        public boolean contains(final Object o) {
            return delegate.containsKey(o);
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
            return delegate.keySet().toArray();
        }

        @Override
        public <T> T[] toArray(final T[] a) {
            return delegate.keySet().toArray(a);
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
            return delegate.keySet().containsAll(c);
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
            return delegate.keySet().hashCode();
        }

        @Override
        public boolean equals(final Object o) {
            if (o == this) {
                return true;
            }
            return delegate.keySet().equals(o);
        }
    }

    private final class EntrySet implements Set<Entry<K, V>> {
        @Override
        public int size() {
            return AFastIterableDelegateMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return AFastIterableDelegateMap.this.isEmpty();
        }

        @Override
        public boolean contains(final Object o) {
            return delegate.entrySet().contains(o);
        }

        @SuppressWarnings({ "unchecked", "rawtypes" })
        @Override
        public Iterator<Entry<K, V>> iterator() {
            if (entryArray != null) {
                return new ArrayCloseableIterator<>(entryArray);
            }
            if (fastIterable == null) {
                fastIterable = new NodeBufferingIterator<NodeImmutableEntry<K, V>>();
                for (final Entry<K, V> e : delegate.entrySet()) {
                    //koloboke reuses/resets its entries, thus we have to make a safe copy
                    fastIterable.add(NodeImmutableEntry.of(e.getKey(), e.getValue()));
                }
            }
            return (Iterator) fastIterable.iterator();
        }

        @Override
        public Object[] toArray() {
            return delegate.entrySet().toArray();
        }

        @Override
        public <T> T[] toArray(final T[] a) {
            return delegate.entrySet().toArray(a);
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
            return delegate.entrySet().containsAll(c);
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
            return delegate.entrySet().hashCode();
        }

        @Override
        public boolean equals(final Object o) {
            if (o == this) {
                return true;
            }
            return delegate.entrySet().equals(o);
        }
    }

}
