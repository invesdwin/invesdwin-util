package de.invesdwin.util.collections.iterable;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.error.FastNoSuchElementException;

@Immutable
public final class EmptyIntegerIterator implements IIntegerIterator {

    private static final EmptyIntegerIterator INSTANCE = new EmptyIntegerIterator();

    private EmptyIntegerIterator() {}

    @Override
    public boolean hasNext() {
        return false;
    }

    @Override
    public int next() {
        throw FastNoSuchElementException.getInstance("EmptyCloseableIterator: always empty");
    }

    @Override
    public void close() {}

    public static EmptyIntegerIterator getInstance() {
        return INSTANCE;
    }

}
