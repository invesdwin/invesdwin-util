package de.invesdwin.util.collections.iterable;

import java.util.concurrent.Future;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.concurrent.future.Futures;

@ThreadSafe
public class FutureIterable<E> implements IGenericIterable<E> {

    private final Future<? extends IGenericIterable<? extends E>> future;

    public FutureIterable(final Future<? extends IGenericIterable<? extends E>> future) {
        this.future = future;
    }

    @SuppressWarnings("unchecked")
    @Override
    public IGenericIterator<E> iterator() {
        try {
            return (IGenericIterator<E>) Futures.get(future).iterator();
        } catch (final InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

}
