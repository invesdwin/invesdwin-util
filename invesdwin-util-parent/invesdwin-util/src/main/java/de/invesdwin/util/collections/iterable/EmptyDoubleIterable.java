package de.invesdwin.util.collections.iterable;

import javax.annotation.concurrent.Immutable;


@Immutable
public final class EmptyDoubleIterable implements IDoubleIterable {

    private static final EmptyDoubleIterable INSTANCE = new EmptyDoubleIterable();

    private EmptyDoubleIterable() {}

    @Override
    public IDoubleIterator iterator() {
        return EmptyDoubleIterator.getInstance();
    }

    public static EmptyDoubleIterable getInstance() {
        return INSTANCE;
    }

    @Override
    public IGenericIterable<Double> asCloseableIterable() {
        return EmptyCloseableIterable.getInstance();
    }

    @Override
    public IGenericIterable<Double> asGenericIterable() {
        return EmptyCloseableIterable.getInstance();
    }

}
