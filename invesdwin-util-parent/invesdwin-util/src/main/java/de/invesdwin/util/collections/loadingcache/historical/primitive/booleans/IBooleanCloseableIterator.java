package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans;

import java.io.Closeable;

public interface IBooleanCloseableIterator extends Closeable {

    boolean hasNext();

    boolean nextBoolean();

    @Override
    void close();

}
