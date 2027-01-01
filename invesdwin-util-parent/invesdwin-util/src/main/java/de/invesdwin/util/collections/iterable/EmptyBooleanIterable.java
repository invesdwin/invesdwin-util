package de.invesdwin.util.collections.iterable;

import javax.annotation.concurrent.Immutable;


@Immutable
public final class EmptyBooleanIterable implements IBooleanIterable {

    private static final EmptyBooleanIterable INSTANCE = new EmptyBooleanIterable();

    private EmptyBooleanIterable() {}

    @Override
    public IBooleanIterator iterator() {
        return EmptyBooleanIterator.getInstance();
    }

    public static EmptyBooleanIterable getInstance() {
        return INSTANCE;
    }

    @Override
    public IGenericIterable<Boolean> asCloseableIterable() {
        return EmptyCloseableIterable.getInstance();
    }

    @Override
    public IGenericIterable<Boolean> asGenericIterable() {
        return EmptyCloseableIterable.getInstance();
    }

}
