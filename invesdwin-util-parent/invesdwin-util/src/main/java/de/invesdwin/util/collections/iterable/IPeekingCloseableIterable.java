package de.invesdwin.util.collections.iterable;

public interface IPeekingCloseableIterable<E> extends IGenericIterable<E> {

    @Override
    IPeekingCloseableIterator<E> iterator();

}
