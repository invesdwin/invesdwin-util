package de.invesdwin.util.collections.iterable.collection;

import java.util.List;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.iterable.collection.arraylist.SynchronizedArrayListCloseableIterable;
import de.invesdwin.util.collections.list.IFastToListProvider;
import de.invesdwin.util.error.FastNoSuchElementException;

/**
 * Indexed forward iterator selected only for lists whose get(index) is O(1), such as a RandomAccess list or
 * concatenated view over two RandomAccess children; captures the end offset at construction. Callers select the
 * sequential iterator otherwise.
 */
@NotThreadSafe
public class RandomAccessListCloseableIterator<E> implements ICloseableIterator<E>, IFastToListProvider<E> {

    private final List<? extends E> list;
    private final int size;
    private int offset = 0;

    public RandomAccessListCloseableIterator(final List<? extends E> list, final int offset, final int count) {
        this.list = list;
        this.offset = offset;
        this.size = count + offset;
        if (list.size() < size) {
            throw new IllegalArgumentException(
                    "Maybe a spot where " + SynchronizedArrayListCloseableIterable.class.getSimpleName()
                            + " is needed: list.size [" + list.size() + "] < size[" + size + "]");
        }
    }

    public RandomAccessListCloseableIterator(final List<? extends E> list) {
        this(list, 0, list.size());
    }

    @Override
    public boolean hasNext() {
        return offset < size;
    }

    @Override
    public E next() {
        if (offset >= size) {
            throw FastNoSuchElementException
                    .getInstance("RandomAccessListCloseableIterator: offset reached size");
        }
        final E value = list.get(offset);
        offset++;
        return value;
    }

    @Override
    public void close() {
        offset = size;
    }

    @SuppressWarnings("unchecked")
    @Override
    public List<E> toList() {
        try {
            if (offset == 0) {
                return (List<E>) list;
            } else {
                return (List<E>) list.subList(offset, list.size());
            }
        } finally {
            close();
        }
    }

    @Override
    public List<E> toList(final List<E> list) {
        list.addAll(toList());
        return list;
    }

}
