package de.invesdwin.util.collections.iterable;


public interface IReverseGenericIterable<E> extends IGenericIterable<E>, IReverseCloseableIterable<E> {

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
