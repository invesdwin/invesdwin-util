package de.invesdwin.util.collections.iterable.concurrent;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.iterable.IGenericIterator;

@ThreadSafe
public class SynchronizedCloseableIterable<E> implements IGenericIterable<E> {

    private final IGenericIterable<E> delegate;

    public SynchronizedCloseableIterable(final IGenericIterable<E> delegate) {
        this.delegate = delegate;
    }

    @Override
    public IGenericIterator<E> iterator() {
        return new SynchronizedCloseableIterator<E>(delegate.iterator());
    }

}
