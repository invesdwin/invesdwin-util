package de.invesdwin.util.collections.iterable.buffer;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.iterable.EmptyDoubleIterator;
import de.invesdwin.util.collections.iterable.IDoubleIterable;
import de.invesdwin.util.collections.iterable.IDoubleIterator;
import de.invesdwin.util.error.FastNoSuchElementException;

@Immutable
public final class EmptyDoubleBufferingIterator implements IDoubleBufferingIterator {

    private static final EmptyDoubleBufferingIterator INSTANCE = new EmptyDoubleBufferingIterator();

    private EmptyDoubleBufferingIterator() {}

    public static EmptyDoubleBufferingIterator getInstance() {
        return INSTANCE;
    }

    @Override
    public void close() {}

    @Override
    public boolean hasNext() {
        return false;
    }

    @Override
    public double next() {
        throw FastNoSuchElementException.getInstance("EmptyBufferingIterator is always empty");
    }

    @Override
    public IDoubleIterator iterator() {
        return EmptyDoubleIterator.getInstance();
    }

    @Override
    public boolean isEmpty() {
        return true;
    }

    @Override
    public double getHead() {
        return Double.NaN;
    }

    @Override
    public double getTail() {
        return Double.NaN;
    }

    @Override
    public boolean prepend(final double element) {
        return false;
    }

    @Override
    public boolean add(final double element) {
        return false;
    }

    @Override
    public boolean addAll(final IDoubleIterator iterator) {
        return false;
    }

    @Override
    public boolean addAll(final IDoubleIterable iterable) {
        return false;
    }

    @Override
    public boolean addAll(final IDoubleBufferingIterator iterable) {
        return false;
    }

    @Override
    public void clear() {}

    @Override
    public int size() {
        return 0;
    }

    @Override
    public boolean consume(final IDoubleIterable iterable) {
        return false;
    }

    @Override
    public boolean consume(final IDoubleIterator iterator) {
        return false;
    }

    @Override
    public boolean consume(final DoubleBufferingIterator iterator) {
        return false;
    }

}
