package de.invesdwin.util.collections.loadingcache.historical.primitive.integers;

import java.io.Closeable;

public interface IIntegerCloseableIterator extends Closeable {

    boolean hasNext();

    int nextInteger();

    @Override
    void close();

}
