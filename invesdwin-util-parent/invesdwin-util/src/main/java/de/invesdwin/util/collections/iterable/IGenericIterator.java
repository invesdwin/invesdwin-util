package de.invesdwin.util.collections.iterable;
import java.io.Closeable;
import java.util.Iterator;

import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerEntry;

public interface IGenericIterator<V> extends Iterator<V>, Closeable {

    @Override
    boolean hasNext();

    @Override
    V next();

    @Override
    void close();

    default IGenericIterator<V> asCloseableIterator() {
        return this;
    }

    static IGenericIterator<IGenericHistoricalEntry<Double>> valueOfDouble(final IGenericIterator<IDoubleEntry> doubleEntries) {
        return new IGenericIterator<IGenericHistoricalEntry<Double>>() {

            private final IGenericIterator<IDoubleEntry> delegate = doubleEntries.asCloseableIterator();

            @Override
            public boolean hasNext() {
                return delegate.hasNext();
            }

            @Override
            public IGenericHistoricalEntry<Double> next() {
                return delegate.next().asHistoricalEntry();
            }

            @Override
            public void close() {
                delegate.close();
            }
        };
    }

    static IGenericIterator<IGenericHistoricalEntry<Integer>> valueOfInteger(
            final IGenericIterator<IIntegerEntry> integerEntries) {
        return new IGenericIterator<IGenericHistoricalEntry<Integer>>() {

            private final IGenericIterator<IIntegerEntry> delegate = integerEntries.asCloseableIterator();

            @Override
            public boolean hasNext() {
                return delegate.hasNext();
            }

            @Override
            public IGenericHistoricalEntry<Integer> next() {
                return delegate.next().asHistoricalEntry();
            }

            @Override
            public void close() {
                delegate.close();
            }
        };
    }

    static <V> IGenericIterator<IGenericHistoricalEntry<V>> valueOf(final IGenericIterator<IGenericHistoricalEntry<V>> iterator) {
        return iterator;
    }

    static <V> IGenericIterator<V> valueOfValues(final IGenericIterator<V> iterator) {
        return iterator;
    }

    static IGenericIterator<IDoubleEntry> valueOfDouble(final IGenericIterable<IGenericHistoricalEntry<Double>> entries) {
        return new ATransformingIterator<IGenericHistoricalEntry<Double>, IDoubleEntry>(entries.iterator()) {
            @Override
            protected IDoubleEntry transform(final IGenericHistoricalEntry<Double> value) {
                return IDoubleEntry.fromBoxed(value);
            }
        };
    }

    static <V> IGenericIterator<V> valueOfEntries(final IGenericIterator<IGenericHistoricalEntry<V>> values) {
        return new IGenericIterator<V>() {

            private final IGenericIterator<IGenericHistoricalEntry<V>> iterator = values;

            @Override
            public V next() {
                return IGenericHistoricalEntry.unwrapEntryValue(iterator.next());
            }

            @Override
            public boolean hasNext() {
                return iterator.hasNext();
            }

            @Override
            public void close() {
                iterator.close();
            }
        };
    }

    static IGenericIterator<IGenericHistoricalEntry<Boolean>> valueOfBoolean(
            final IGenericIterator<IBooleanEntry> booleanEntries) {
        return new IGenericIterator<IGenericHistoricalEntry<Boolean>>() {

            private final IGenericIterator<IBooleanEntry> delegate = booleanEntries.asCloseableIterator();

            @Override
            public boolean hasNext() {
                return delegate.hasNext();
            }

            @Override
            public IGenericHistoricalEntry<Boolean> next() {
                return delegate.next().asHistoricalEntry();
            }

            @Override
            public void close() {
                delegate.close();
            }
        };
    }

}
