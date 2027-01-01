package de.invesdwin.util.collections.iterable.concurrent.readwrite;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.iterable.IGenericIterator;
import de.invesdwin.util.concurrent.lock.readwrite.IReadWriteLock;

@ThreadSafe
public class ReadWriteLockedCloseableIterable<E> implements IGenericIterable<E> {

    private final IGenericIterable<E> delegate;
    private final IReadWriteLock lock;

    public ReadWriteLockedCloseableIterable(final IGenericIterable<E> delegate, final IReadWriteLock lock) {
        this.delegate = delegate;
        this.lock = lock;
    }

    @Override
    public IGenericIterator<E> iterator() {
        return new ReadWriteLockedCloseableIterator<E>(delegate.iterator(), lock);
    }

}
