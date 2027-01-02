package de.invesdwin.util.collections.iterable.skip;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.iterable.IGenericIterator;

@Immutable
public abstract class ASkippingIterable<E> implements IGenericIterable<E> {

    protected final IGenericIterable<? extends E> delegate;

    public ASkippingIterable(final IGenericIterable<? extends E> delegate) {
        this.delegate = delegate;
    }

    @Override
    public IGenericIterator<E> iterator() {
        return new ASkippingIterator<E>(delegate.iterator()) {
            @Override
            protected boolean skip(final E element) {
                return ASkippingIterable.this.skip(element);
            }
        };
    }

    protected abstract boolean skip(E element);

}
