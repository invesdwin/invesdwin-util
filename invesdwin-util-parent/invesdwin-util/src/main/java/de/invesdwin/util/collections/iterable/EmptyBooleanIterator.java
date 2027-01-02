package de.invesdwin.util.collections.iterable;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.error.FastNoSuchElementException;

@Immutable
public final class EmptyBooleanIterator implements IBooleanIterator {

    private static final EmptyBooleanIterator INSTANCE = new EmptyBooleanIterator();

    private EmptyBooleanIterator() {}

    @Override
    public boolean hasNext() {
        return false;
    }

    @Override
    public boolean next() {
        throw FastNoSuchElementException.getInstance("EmptyCloseableIterator: always empty");
    }

    @Override
    public void close() {}

    public static EmptyBooleanIterator getInstance() {
        return INSTANCE;
    }

}
