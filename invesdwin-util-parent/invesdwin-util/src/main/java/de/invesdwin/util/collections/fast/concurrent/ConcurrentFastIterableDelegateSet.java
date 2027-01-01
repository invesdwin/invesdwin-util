package de.invesdwin.util.collections.fast.concurrent;

import java.util.Collection;
import java.util.Set;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.iterable.buffer.BufferingIterator;
import de.invesdwin.util.collections.iterable.collection.ArrayCloseableIterator;

/**
 * Fast iterable set backed by a concurrent delegate: reads delegate directly without synchronization and parses cached
 * arrays/iterators published volatile after the serialized write invalidations.
 */
@ThreadSafe
public class ConcurrentFastIterableDelegateSet<E> extends ASynchronizedFastIterableDelegateSet<E> {

    public ConcurrentFastIterableDelegateSet(final Set<E> delegate) {
        super(delegate);
    }

    @Override
    protected Set<E> newDelegate() {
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
    public boolean contains(final Object o) {
        return delegate.contains(o);
    }

    @Override
    public ICloseableIterator<E> iterator() {
        final E[] arrayCopy = array;
        if (arrayCopy != null) {
            return new ArrayCloseableIterator<>(arrayCopy);
        }
        final BufferingIterator<E> fastIterableCopy = fastIterable;
        if (fastIterableCopy != null) {
            return fastIterableCopy.iterator();
        }
        synchronized (this) {
            if (fastIterable == null) {
                fastIterable = new BufferingIterator<E>(delegate);
            }
            return fastIterable.iterator();
        }
    }

    @Override
    public Object[] toArray() {
        return delegate.toArray();
    }

    @Override
    public <T> T[] toArray(final T[] a) {
        return delegate.toArray(a);
    }

    @Override
    public boolean containsAll(final Collection<?> c) {
        return delegate.containsAll(c);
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

}
