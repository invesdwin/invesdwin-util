package de.invesdwin.util.collections.fast.concurrent;

import java.util.Collection;
import java.util.Iterator;
import java.util.Map;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.bean.tuple.NodeImmutableEntry;
import de.invesdwin.util.collections.iterable.buffer.NodeBufferingIterator;
import de.invesdwin.util.collections.iterable.collection.ArrayCloseableIterator;

/**
 * Fast iterable map backed by a concurrent delegate: hot reads use the concurrent delegate directly while cached
 * array/iterator snapshots publish volatile after serialized writes; lazy snapshot construction takes the write guard
 * only once per invalidation.
 */
@ThreadSafe
public class ConcurrentFastIterableDelegateMap<K, V> extends ASynchronizedFastIterableDelegateMap<K, V> {

    public ConcurrentFastIterableDelegateMap(final Map<K, V> delegate) {
        super(delegate);
    }

    @Override
    protected Map<K, V> newDelegate() {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean isEmpty() {
        return delegate.isEmpty();
    }

    @Override
    public int size() {
        return delegate.size();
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

    @Override
    protected Object[] valuesToArray() {
        return delegate.values().toArray();
    }

    @Override
    protected <T> T[] valuesToArray(final T[] a) {
        return delegate.values().toArray(a);
    }

    @Override
    protected boolean valuesContainsAll(final Collection<?> c) {
        return delegate.values().containsAll(c);
    }

    @Override
    protected int valuesHashCode() {
        return delegate.values().hashCode();
    }

    @Override
    protected boolean valuesEquals(final Object o) {
        return delegate.values().equals(o);
    }

    @Override
    protected Object[] keysToArray() {
        return delegate.keySet().toArray();
    }

    @Override
    protected <T> T[] keysToArray(final T[] a) {
        return delegate.keySet().toArray(a);
    }

    @Override
    protected boolean keysContainsAll(final Collection<?> c) {
        return delegate.keySet().containsAll(c);
    }

    @Override
    protected int keysHashCode() {
        return delegate.keySet().hashCode();
    }

    @Override
    protected boolean keysEquals(final Object o) {
        return delegate.keySet().equals(o);
    }

    @Override
    protected boolean entriesContains(final Object o) {
        return delegate.entrySet().contains(o);
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    @Override
    protected Iterator<Entry<K, V>> newEntryIterator() {
        final Entry<K, V>[] arrayCopy = entryArray;
        if (arrayCopy != null) {
            return new ArrayCloseableIterator<>(arrayCopy);
        }
        final NodeBufferingIterator<NodeImmutableEntry<K, V>> fastIterableCopy = fastIterable;
        if (fastIterableCopy != null) {
            return (Iterator) fastIterableCopy.iterator();
        }
        synchronized (this) {
            if (fastIterable == null) {
                fastIterable = new NodeBufferingIterator<NodeImmutableEntry<K, V>>();
                for (final Entry<K, V> e : delegate.entrySet()) {
                    //koloboke and other maps reuse/reset their entries, thus we have to make a safe copy
                    fastIterable.add(NodeImmutableEntry.of(e.getKey(), e.getValue()));
                }
            }
            return (Iterator) fastIterable.iterator();
        }
    }

    @Override
    protected Object[] entriesToArray() {
        return delegate.entrySet().toArray();
    }

    @Override
    protected <T> T[] entriesToArray(final T[] a) {
        return delegate.entrySet().toArray(a);
    }

    @Override
    protected boolean entriesContainsAll(final Collection<?> c) {
        return delegate.entrySet().containsAll(c);
    }

    @Override
    protected int entriesHashCode() {
        return delegate.entrySet().hashCode();
    }

    @Override
    protected boolean entriesEquals(final Object o) {
        return delegate.entrySet().equals(o);
    }

}
