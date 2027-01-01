package de.invesdwin.util.collections.iterable;

import java.io.Closeable;

import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerEntry;
import de.invesdwin.util.math.decimal.Decimal;

public interface IIntegerIterator extends Closeable {

    boolean hasNext();

    int next();

    @Override
    void close();

    default IGenericIterator<Decimal> asDecimalCloseableIterator() {
        final IGenericIterator<Decimal> iterator = new IGenericIterator<Decimal>() {

            @Override
            public boolean hasNext() {
                return IIntegerIterator.this.hasNext();
            }

            @Override
            public Decimal next() {
                return Decimal.valueOf(IIntegerIterator.this.next());
            }

            @Override
            public void close() {
                IIntegerIterator.this.close();
            }
        };
        return iterator;
    }

    default IGenericIterator<Integer> asCloseableIterator() {
        final IGenericIterator<Integer> iterator = new IGenericIterator<Integer>() {

            @Override
            public boolean hasNext() {
                return IIntegerIterator.this.hasNext();
            }

            @Override
            public Integer next() {
                return IIntegerIterator.this.next();
            }

            @Override
            public void close() {
                IIntegerIterator.this.close();
            }
        };
        return iterator;
    }

    default IGenericIterator<Integer> asGenericIterator() {
        return new IGenericIterator<Integer>() {

            private final IGenericIterator<Integer> delegate = IIntegerIterator.this.asCloseableIterator();

            @Override
            public boolean hasNext() {
                return delegate.hasNext();
            }

            @Override
            public Integer next() {
                return delegate.next();
            }

            @Override
            public void close() {
                delegate.close();
            }
        };
    }

    static IIntegerIterator valueOfValues(final IGenericIterable<Integer> values) {
        return new IIntegerIterator() {

            private final IGenericIterator<Integer> iterator = values.iterator();

            @Override
            public int next() {
                return iterator.next();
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

    static IIntegerIterator valueOfEntries(final IGenericIterator<IIntegerEntry> values) {
        return new IIntegerIterator() {

            private final IGenericIterator<IIntegerEntry> iterator = values;

            @Override
            public int next() {
                return IIntegerEntry.unwrapEntryValue(iterator.next());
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

}
