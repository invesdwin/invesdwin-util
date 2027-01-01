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
        return new IGenericIterator<IGenericHistoricalEntry<V>>() {

            @Override
            public boolean hasNext() {
                return iterator.hasNext();
            }

            @Override
            public IGenericHistoricalEntry<V> next() {
                return IGenericHistoricalEntry.valueOf(iterator.next());
            }

            @Override
            public void close() {
                iterator.close();
            }
        };
    }

    static <V> IGenericIterator<V> valueOfValues(final IGenericIterator<V> iterator) {
        return new IGenericIterator<V>() {

            @Override
            public boolean hasNext() {
                return iterator.hasNext();
            }

            @Override
            public V next() {
                return iterator.next();
            }

            @Override
            public void close() {
                iterator.close();
            }
        };
    }

    static IGenericIterator<IDoubleEntry> valueOfDouble(final IGenericIterable<IGenericHistoricalEntry<Double>> entries) {
        return new IGenericIterator<IDoubleEntry>() {

            private final IGenericIterator<IDoubleEntry> delegate = new ATransformingIterable<IGenericHistoricalEntry<Double>, IDoubleEntry>(
                    entries) {
                @Override
                protected IDoubleEntry transform(final IGenericHistoricalEntry<Double> value) {
                    return IDoubleEntry.fromBoxed(value);
                }
            }.iterator();

            @Override
            public boolean hasNext() {
                return delegate.hasNext();
            }

            @Override
            public IDoubleEntry next() {
                return delegate.next();
            }

            @Override
            public void close() {
                delegate.close();
            }
        };
    }

    static IGenericIterator<IIntegerEntry> valueOfInteger(final IGenericIterable<IGenericHistoricalEntry<Integer>> entries) {
        return new IGenericIterator<IIntegerEntry>() {

            private final IGenericIterator<IIntegerEntry> delegate = new ATransformingIterable<IGenericHistoricalEntry<Integer>, IIntegerEntry>(
                    entries) {
                @Override
                protected IIntegerEntry transform(final IGenericHistoricalEntry<Integer> value) {
                    return IIntegerEntry.fromBoxed(value);
                }
            }.iterator();

            @Override
            public boolean hasNext() {
                return delegate.hasNext();
            }

            @Override
            public IIntegerEntry next() {
                return delegate.next();
            }

            @Override
            public void close() {
                delegate.close();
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

    static IGenericIterator<IBooleanEntry> valueOfBoolean(final IGenericIterable<IGenericHistoricalEntry<Boolean>> entries) {
        return new IGenericIterator<IBooleanEntry>() {

            private final IGenericIterator<IBooleanEntry> delegate = new ATransformingIterable<IGenericHistoricalEntry<Boolean>, IBooleanEntry>(
                    entries) {
                @Override
                protected IBooleanEntry transform(final IGenericHistoricalEntry<Boolean> value) {
                    return IBooleanEntry.fromBoxed(value);
                }
            }.iterator();

            @Override
            public boolean hasNext() {
                return delegate.hasNext();
            }

            @Override
            public IBooleanEntry next() {
                return delegate.next();
            }

            @Override
            public void close() {
                delegate.close();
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
