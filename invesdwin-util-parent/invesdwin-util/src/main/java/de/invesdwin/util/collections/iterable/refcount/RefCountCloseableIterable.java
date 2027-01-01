package de.invesdwin.util.collections.iterable.refcount;

import java.util.concurrent.atomic.AtomicInteger;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.iterable.IGenericIterator;
import de.invesdwin.util.lang.string.description.TextDescription;

@ThreadSafe
public class RefCountCloseableIterable<E> implements IGenericIterable<E> {

    protected final TextDescription name;
    protected volatile boolean used = false;
    private final IGenericIterable<E> delegate;
    private final AtomicInteger refCount;

    public RefCountCloseableIterable(final TextDescription name, final IGenericIterable<E> delegate) {
        this(name, delegate, new AtomicInteger());
    }

    public RefCountCloseableIterable(final TextDescription name, final IGenericIterable<E> delegate,
            final AtomicInteger refCount) {
        this.name = name;
        this.delegate = delegate;
        this.refCount = refCount;
    }

    public IGenericIterable<E> getDelegate() {
        return delegate;
    }

    public AtomicInteger getRefCount() {
        return refCount;
    }

    public boolean isUsed() {
        return used;
    }

    @Override
    public IGenericIterator<E> iterator() {
        used = true;
        return new RefCountCloseableIterator<E>(name, delegate.iterator(), refCount);
    }

}
