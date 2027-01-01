package de.invesdwin.util.collections.iterable;

import java.io.Closeable;

import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleEntry;
import de.invesdwin.util.math.Doubles;
import de.invesdwin.util.math.decimal.Decimal;

public interface IDoubleIterator extends Closeable {

    boolean hasNext();

    double next();

    @Override
    void close();

    default IGenericIterator<Decimal> asDecimalCloseableIterator() {
        final IGenericIterator<Decimal> iterator = new IGenericIterator<Decimal>() {

            @Override
            public boolean hasNext() {
                return IDoubleIterator.this.hasNext();
            }

            @Override
            public Decimal next() {
                return Decimal.nanToNull(IDoubleIterator.this.next());
            }

            @Override
            public void close() {
                IDoubleIterator.this.close();
            }
        };
        return iterator;
    }

    default IGenericIterator<Double> asCloseableIterator() {
        final IGenericIterator<Double> iterator = new IGenericIterator<Double>() {

            @Override
            public boolean hasNext() {
                return IDoubleIterator.this.hasNext();
            }

            @Override
            public Double next() {
                return Doubles.nanToNull(IDoubleIterator.this.next());
            }

            @Override
            public void close() {
                IDoubleIterator.this.close();
            }
        };
        return iterator;
    }

    default IGenericIterator<Double> asGenericIterator() {
        return new IGenericIterator<Double>() {

            private final IGenericIterator<Double> delegate = IDoubleIterator.this.asCloseableIterator();

            @Override
            public boolean hasNext() {
                return delegate.hasNext();
            }

            @Override
            public Double next() {
                return delegate.next();
            }

            @Override
            public void close() {
                delegate.close();
            }
        };
    }

    static IDoubleIterator valueOfValues(final IGenericIterable<Double> values) {
        return new IDoubleIterator() {

            private final IGenericIterator<Double> iterator = values.iterator();

            @Override
            public double next() {
                return Doubles.nullToNan(iterator.next());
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

    static IDoubleIterator valueOfEntries(final IGenericIterator<IDoubleEntry> values) {
        return new IDoubleIterator() {

            private final IGenericIterator<IDoubleEntry> iterator = values;

            @Override
            public double next() {
                return IDoubleEntry.unwrapEntryValue(iterator.next());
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
