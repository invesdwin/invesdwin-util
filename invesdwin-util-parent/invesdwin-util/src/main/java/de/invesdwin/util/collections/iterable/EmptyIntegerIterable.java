package de.invesdwin.util.collections.iterable;

import javax.annotation.concurrent.Immutable;


@Immutable
public final class EmptyIntegerIterable implements IIntegerIterable {

    private static final EmptyIntegerIterable INSTANCE = new EmptyIntegerIterable();

    private EmptyIntegerIterable() {}

    @Override
    public IIntegerIterator iterator() {
        return EmptyIntegerIterator.getInstance();
    }

    public static EmptyIntegerIterable getInstance() {
        return INSTANCE;
    }

    @Override
    public IGenericIterable<Integer> asCloseableIterable() {
        return EmptyCloseableIterable.getInstance();
    }

    @Override
    public IGenericIterable<Integer> asGenericIterable() {
        return EmptyCloseableIterable.getInstance();
    }

}
