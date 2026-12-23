package de.invesdwin.util.collections.iterable.collection;

import java.util.Iterator;
import java.util.List;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.error.FastNoSuchElementException;

/**
 * Sequential forward iterator delegated through {@link List#iterator()} instead of indexed get access,
 * reusable for any {@link List} including linked, concatenated and other non-random-access implementations.
 * Bounded instances stop after the given count; unbounded instances follow the delegate iterator until exhaustion.
 * The {@link ListCloseableIterable} facade selects this iterator for non-random-access lists.
 */
@NotThreadSafe
public class ListIteratorCloseableIterator<E> implements ICloseableIterator<E> {

    private final Iterator<? extends E> iterator;
    private int remaining;

    public ListIteratorCloseableIterator(final List<? extends E> list, final int offset, final int count) {
        final int endOffset = offset + count;
        if (offset < 0 || count < 0 || endOffset < 0 || endOffset > list.size()) {
            throw new IllegalArgumentException("ListIteratorCloseableIterator: invalid range offset [" + offset
                    + "] and count [" + count + "] for list.size [" + list.size() + "]");
        }
        this.iterator = list.iterator();
        for (int i = 0; i < offset; i++) {
            this.iterator.next();
        }
        this.remaining = count;
    }

    public ListIteratorCloseableIterator(final List<? extends E> list) {
        this.iterator = list.iterator();
        this.remaining = -1;
    }

    @Override
    public boolean hasNext() {
        return (remaining < 0 || remaining > 0) && iterator.hasNext();
    }

    @Override
    public E next() {
        if (!hasNext()) {
            close();
            throw FastNoSuchElementException
                    .getInstance("ListIteratorCloseableIterator: hasNext returned false");
        }
        if (remaining > 0) {
            remaining--;
        }
        return iterator.next();
    }

    @Override
    public void close() {
        remaining = 0;
    }

}
