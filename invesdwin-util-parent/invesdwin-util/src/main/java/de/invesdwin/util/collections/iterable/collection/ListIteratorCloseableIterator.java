package de.invesdwin.util.collections.iterable.collection;

import java.io.Closeable;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.list.IFastToListProvider;
import de.invesdwin.util.error.FastNoSuchElementException;

/**
 * Sequential forward iterator delegated through child iterators instead of indexed get access: single-list instances
 * use {@link List#iterator()}, and two-child instances concatenate both iterators in order. Bounded instances stop
 * after the given count; unbounded instances follow the delegate iterator until exhaustion. close() stops traversal
 * and closes Closeable children once. The {@link ListCloseableIterable} facade selects this iterator for
 * non-random-access lists; ConcatenatedUnmodifiableList uses the two-child constructor when indexed traversal is not
 * applicable to both children.
 */
@NotThreadSafe
public class ListIteratorCloseableIterator<E> implements ICloseableIterator<E>, IFastToListProvider<E> {

    private final Iterator<? extends E> firstIterator;
    private final Iterator<? extends E> secondIterator;
    private boolean onFirst;
    private Iterator<? extends E> currentIterator;
    private int remaining;
    private boolean closed;

    public ListIteratorCloseableIterator(final List<? extends E> list, final int offset, final int count) {
        final int endOffset = offset + count;
        if (offset < 0 || count < 0 || endOffset < 0 || endOffset > list.size()) {
            throw new IllegalArgumentException("ListIteratorCloseableIterator: invalid range offset [" + offset
                    + "] and count [" + count + "] for list.size [" + list.size() + "]");
        }
        this.firstIterator = list.iterator();
        for (int i = 0; i < offset; i++) {
            this.firstIterator.next();
        }
        this.secondIterator = null;
        this.currentIterator = this.firstIterator;
        this.onFirst = false;
        this.remaining = count;
    }

    public ListIteratorCloseableIterator(final List<? extends E> list) {
        this.firstIterator = list.iterator();
        this.secondIterator = null;
        this.currentIterator = this.firstIterator;
        this.onFirst = false;
        this.remaining = -1;
    }

    public ListIteratorCloseableIterator(final Iterator<? extends E> firstIterator,
            final Iterator<? extends E> secondIterator) {
        this.firstIterator = firstIterator;
        this.secondIterator = secondIterator;
        this.currentIterator = firstIterator;
        this.onFirst = true;
        this.remaining = -1;
    }

    @Override
    public boolean hasNext() {
        if (closed) {
            return false;
        }
        if (onFirst && !currentIterator.hasNext()) {
            onFirst = false;
            currentIterator = secondIterator;
        }
        return (remaining < 0 || remaining > 0) && currentIterator.hasNext();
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
        return currentIterator.next();
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        remaining = 0;
        closeQuietly(firstIterator);
        if (secondIterator != null && secondIterator != firstIterator) {
            closeQuietly(secondIterator);
        }
    }

    @Override
    public List<E> toList() {
        final ArrayList<E> result = new ArrayList<E>(remaining > 0 ? remaining : 0);
        try {
            while (hasNext()) {
                result.add(next());
            }
            return result;
        } finally {
            close();
        }
    }

    @Override
    public List<E> toList(final List<E> list) {
        try {
            while (hasNext()) {
                list.add(next());
            }
            return list;
        } finally {
            close();
        }
    }

    private static void closeQuietly(final Iterator<?> iterator) {
        if (iterator instanceof Closeable) {
            try {
                ((Closeable) iterator).close();
            } catch (final IOException e) {
                throw new RuntimeException(e);
            }
        }
    }

}
