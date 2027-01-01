package de.invesdwin.util.collections.iterable.internal;

import de.invesdwin.util.collections.iterable.IGenericIterator;

public interface ICloseableIteratorImpl<E> extends IGenericIterator<E> {

    boolean isClosed();

}
