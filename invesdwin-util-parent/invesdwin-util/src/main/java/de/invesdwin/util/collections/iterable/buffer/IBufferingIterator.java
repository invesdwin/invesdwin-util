package de.invesdwin.util.collections.iterable.buffer;

import java.util.Iterator;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.iterable.IGenericIterator;

public interface IBufferingIterator<E> extends IGenericIterator<E>, IGenericIterable<E> {

    boolean isEmpty();

    E getHead();

    E getTail();

    /**
     * Prepends the element at head of the list
     */
    boolean prepend(E element);

    /**
     * Adds the element at tail of the list
     */
    boolean add(E element);

    boolean addAll(IGenericIterator<? extends E> iterator);

    boolean addAll(Iterator<? extends E> iterator);

    boolean addAll(Iterable<? extends E> iterable);

    boolean addAll(IGenericIterable<? extends E> iterable);

    boolean addAll(IBufferingIterator<E> iterable);

    boolean remove(E element);

    void clear();

    int size();

    /**
     * If given a BufferingIterator, it will get added to this one and emptied. This is a lot faster than using addAll.
     */
    boolean consume(Iterable<? extends E> iterable);

    /**
     * If given a BufferingIterator, it will get added to this one and emptied. This is a lot faster than using addAll.
     */
    boolean consume(Iterator<? extends E> iterator);

    /**
     * If given a BufferingIterator, it will get added to this one and emptied. This is a lot faster than using addAll.
     */
    boolean consume(IBufferingIterator<E> iterator);

    IGenericIterable<E> snapshot();

    default IGenericIterable<E> asConsumingIterable() {
        return new IGenericIterable<E>() {
            @Override
            public IGenericIterator<E> iterator() {
                return IBufferingIterator.this;
            }
        };
    }

}
