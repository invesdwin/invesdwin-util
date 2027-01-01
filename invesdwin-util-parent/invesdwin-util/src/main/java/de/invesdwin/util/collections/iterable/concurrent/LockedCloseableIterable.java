package de.invesdwin.util.collections.iterable.concurrent;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.iterable.IGenericIterator;
import de.invesdwin.util.concurrent.lock.ILock;

@ThreadSafe
public class LockedCloseableIterable<E> implements IGenericIterable<E> {

    private final IGenericIterable<E> delegate;
    private final ILock lock;

    public LockedCloseableIterable(final IGenericIterable<E> delegate, final ILock lock) {
        this.delegate = delegate;
        this.lock = lock;
    }

    @Override
    public IGenericIterator<E> iterator() {
        return new LockedCloseableIterator<E>(delegate.iterator(), lock);
    }

}
