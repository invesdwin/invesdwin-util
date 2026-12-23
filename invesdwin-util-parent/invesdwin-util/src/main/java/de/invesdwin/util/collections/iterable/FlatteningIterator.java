package de.invesdwin.util.collections.iterable;

import java.util.Iterator;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.error.FastNoSuchElementException;

@NotThreadSafe
public class FlatteningIterator<E> implements ICloseableIterator<E> {

    private final ICloseableIterator<? extends Iterator<? extends E>> delegate;
    private ICloseableIterator<? extends E> curIterator;

    @SafeVarargs
    public FlatteningIterator(final Iterator<? extends E>... delegate) {
        this.delegate = WrapperCloseableIterable.maybeWrap(delegate).iterator();
    }

    public FlatteningIterator(final ICloseableIterator<? extends Iterator<? extends E>> delegate) {
        this.delegate = delegate;
    }

    @SuppressWarnings("deprecation")
    @Override
    public boolean hasNext() {
        if (curIterator == null) {
            if (!delegate.hasNext()) {
                return false;
            }
            curIterator = delegateNext();
        }
        while (true) {
            final ICloseableIterator<? extends E> curIteratorCopy = curIterator;
            if (curIteratorCopy != null && curIteratorCopy.hasNext()) {
                return true;
            } else if (delegate.hasNext()) {
                nextIterator();
            } else {
                return false;
            }
        }
    }

    private void nextIterator() {
        final ICloseableIterator<? extends E> curIteratorCopy = curIterator;
        if (curIteratorCopy != null) {
            curIteratorCopy.close();
            curIterator = null;
        }
        curIterator = delegateNext();
    }

    @Override
    public E next() {
        if (curIterator == null) {
            if (!delegate.hasNext()) {
                throw FastNoSuchElementException.getInstance("FlatteningIterator: delegate has no next");
            }
            curIterator = delegateNext();
        }
        while (true) {
            final ICloseableIterator<? extends E> curIteratorCopy = curIterator;
            if (curIteratorCopy != null && curIteratorCopy.hasNext()) {
                final E next = curIteratorCopy.next();
                if (next == null) {
                    throw new NullPointerException("FlatteningIterator: next() curIterator.next() returned null");
                }
                return next;
            } else if (!delegate.hasNext()) {
                break;
            } else {
                nextIterator();
            }
        }
        throw FastNoSuchElementException.getInstance("FlatteningIterator: curIterator is null");
    }

    @SuppressWarnings("deprecation")
    private ICloseableIterator<? extends E> delegateNext() {
        final Iterator<? extends E> delegateNext = delegate.next();
        if (delegateNext == null) {
            throw new NullPointerException("FlatteningIterator: delegateNext() delegate.next() returned null");
        }
        return WrapperCloseableIterator.maybeWrap(delegateNext);
    }

    @Override
    public void close() {
        /*
         * WARNING: not closing the rest of the iterators, since this could lead to additional data being loaded by
         * ATimeSeriesDB because further iterators are created lazy. Instead the delegate has to decide if it should
         * close the iterators it has available next. In most cases it is fine and faster to just discard further
         * iterators.
         */
        //        while (curIterator != null) {
        //            curIterator.close();
        //            if (delegate.hasNext()) {
        //                curIterator = WrapperCloseableIterator.maybeWrap(delegate.next());
        //            } else {
        //                curIterator = null;
        //            }
        //        }
        final ICloseableIterator<? extends E> curIteratorCopy = curIterator;
        if (curIteratorCopy != null) {
            curIteratorCopy.close();
            curIterator = null;
        }
        delegate.close();
    }

}
