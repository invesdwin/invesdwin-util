package de.invesdwin.util.collections.iterable;

import java.io.Closeable;
import java.io.IOException;
import java.util.Iterator;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.error.FastNoSuchElementException;

/**
 * Reusable sequential iterator concatenating two child iterators: traverses first until exhausted, then second.
 * close() stops traversal and closes Closeable children once. Use only when child traversal is suitable; indexed
 * traversal over two RandomAccess children belongs to RandomAccessListCloseableIterator.
 */
@NotThreadSafe
public class ConcatenatedCloseableIterator<E> implements ICloseableIterator<E> {

    private final Iterator<? extends E> first;
    private final Iterator<? extends E> second;
    private boolean onFirst = true;
    private Iterator<? extends E> current;
    private boolean closed = false;

    public ConcatenatedCloseableIterator(final Iterator<? extends E> first, final Iterator<? extends E> second) {
        this.first = first;
        this.second = second;
        this.current = first;
    }

    @Override
    public boolean hasNext() {
        if (closed) {
            return false;
        }
        if (onFirst && !current.hasNext()) {
            onFirst = false;
            current = second;
        }
        return current.hasNext();
    }

    @Override
    public E next() {
        if (!hasNext()) {
            throw FastNoSuchElementException.getInstance("ConcatenatedCloseableIterator: iterator end reached");
        }
        return current.next();
    }

    @Override
    public void remove() {
        throw new UnsupportedOperationException();
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        closeQuietly(first);
        if (second != first) {
            closeQuietly(second);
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
