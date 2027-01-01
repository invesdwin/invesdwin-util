package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles;

import java.io.Closeable;

public interface IDoubleCloseableIterator extends Closeable {

    boolean hasNext();

    double nextDouble();

    @Override
    void close();

}
