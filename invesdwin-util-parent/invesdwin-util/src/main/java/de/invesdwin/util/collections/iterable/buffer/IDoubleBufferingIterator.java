package de.invesdwin.util.collections.iterable.buffer;

import de.invesdwin.util.collections.iterable.IDoubleIterable;
import de.invesdwin.util.collections.iterable.IDoubleIterator;

public interface IDoubleBufferingIterator extends IDoubleIterator, IDoubleIterable {

    boolean isEmpty();

    double getHead();

    double getTail();

    /**
     * Prepends the element at head of the list
     */
    boolean prepend(double element);

    /**
     * Adds the element at tail of the list
     */
    boolean add(double element);

    boolean addAll(IDoubleIterator iterator);

    boolean addAll(IDoubleIterable iterable);

    boolean addAll(IDoubleBufferingIterator iterable);

    void clear();

    int size();

    /**
     * If given a BufferingIterator, it will get added to this one and emptied. This is a lot faster than using addAll.
     */
    boolean consume(IDoubleIterator iterator);

    /**
     * If given a BufferingIterator, it will get added to this one and emptied. This is a lot faster than using addAll.
     */
    boolean consume(IDoubleIterable iterable);

    /**
     * If given a BufferingIterator, it will get added to this one and emptied. This is a lot faster than using addAll.
     */
    boolean consume(DoubleBufferingIterator iterator);

}
