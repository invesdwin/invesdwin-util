package de.invesdwin.util.collections.iterable;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.error.FastNoSuchElementException;

@Immutable
public final class EmptyDoubleIterator implements IDoubleIterator {

    private static final EmptyDoubleIterator INSTANCE = new EmptyDoubleIterator();

    private EmptyDoubleIterator() {}

    @Override
    public boolean hasNext() {
        return false;
    }

    @Override
    public double next() {
        throw FastNoSuchElementException.getInstance("EmptyCloseableIterator: always empty");
    }

    @Override
    public void close() {}

    public static EmptyDoubleIterator getInstance() {
        return INSTANCE;
    }

}
