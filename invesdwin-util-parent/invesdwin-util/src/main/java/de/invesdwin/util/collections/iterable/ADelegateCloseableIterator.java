package de.invesdwin.util.collections.iterable;

import javax.annotation.concurrent.NotThreadSafe;

@NotThreadSafe
public abstract class ADelegateCloseableIterator<E> implements IGenericIterator<E> {

    private IGenericIterator<E> delegate;

    @SuppressWarnings("unchecked")
    protected IGenericIterator<E> getDelegate() {
        if (delegate == null) {
            delegate = (IGenericIterator<E>) newDelegate();
        }
        return delegate;
    }

    protected abstract IGenericIterator<? extends E> newDelegate();

    @Override
    public boolean hasNext() {
        return getDelegate().hasNext();
    }

    @Override
    public E next() {
        return getDelegate().next();
    }

    @Override
    public void close() {
        if (delegate != null) {
            delegate.close();
        }
        delegate = EmptyCloseableIterator.getInstance();
    }

}
