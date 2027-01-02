package de.invesdwin.util.collections.iterable.concurrent;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.iterable.IGenericIterator;
import de.invesdwin.util.concurrent.lock.ILock;

@ThreadSafe
public class LockedCloseableIterator<E> implements IGenericIterator<E> {

    private final IGenericIterator<E> delegate;
    private final ILock lock;

    public LockedCloseableIterator(final IGenericIterator<E> delegate, final ILock lock) {
        this.delegate = delegate;
        this.lock = lock;
    }

    @Override
    public boolean hasNext() {
        lock.lock();
        try {
            return delegate.hasNext();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public E next() {
        lock.lock();
        try {
            return delegate.next();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void remove() {
        lock.lock();
        try {
            delegate.remove();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void close() {
        lock.lock();
        try {
            delegate.close();
        } finally {
            lock.unlock();
        }
    }

}
