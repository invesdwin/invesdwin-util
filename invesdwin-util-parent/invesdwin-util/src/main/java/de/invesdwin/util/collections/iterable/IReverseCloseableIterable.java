package de.invesdwin.util.collections.iterable;

public interface IReverseCloseableIterable<E> extends IGenericIterable<E> {

    IGenericIterator<E> reverseIterator();

    default IGenericIterable<E> reverseIterable() {
        return new IGenericIterable<E>() {
            @Override
            public IGenericIterator<E> iterator() {
                return reverseIterator();
            }
        };
    }

}
