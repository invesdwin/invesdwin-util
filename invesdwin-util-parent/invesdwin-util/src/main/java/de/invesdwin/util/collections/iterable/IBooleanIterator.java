package de.invesdwin.util.collections.iterable;

import java.io.Closeable;

import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanEntry;
import de.invesdwin.util.math.Booleans;
import de.invesdwin.util.math.Doubles;
import de.invesdwin.util.math.decimal.Decimal;

public interface IBooleanIterator extends Closeable {

    boolean hasNext();

    boolean next();

    @Override
    void close();

    default IGenericIterator<Decimal> asDecimalCloseableIterator() {
        final IGenericIterator<Decimal> iterator = new IGenericIterator<Decimal>() {

            @Override
            public boolean hasNext() {
                return IBooleanIterator.this.hasNext();
            }

            @Override
            public Decimal next() {
                return Decimal.valueOf(Doubles.checkedCast(IBooleanIterator.this.next()));
            }

            @Override
            public void close() {
                IBooleanIterator.this.close();
            }
        };
        return iterator;
    }

    default IGenericIterator<Boolean> asCloseableIterator() {
        final IGenericIterator<Boolean> iterator = new IGenericIterator<Boolean>() {

            @Override
            public boolean hasNext() {
                return IBooleanIterator.this.hasNext();
            }

            @Override
            public Boolean next() {
                return IBooleanIterator.this.next();
            }

            @Override
            public void close() {
                IBooleanIterator.this.close();
            }
        };
        return iterator;
    }

    default IGenericIterator<Boolean> asGenericIterator() {
        return new IGenericIterator<Boolean>() {

            private final IGenericIterator<Boolean> delegate = IBooleanIterator.this.asCloseableIterator();

            @Override
            public boolean hasNext() {
                return delegate.hasNext();
            }

            @Override
            public Boolean next() {
                return delegate.next();
            }

            @Override
            public void close() {
                delegate.close();
            }
        };
    }

    static IBooleanIterator valueOfValues(final IGenericIterable<Boolean> values) {
        return new IBooleanIterator() {

            private final IGenericIterator<Boolean> iterator = values.iterator();

            @Override
            public boolean next() {
                return Booleans.nullToFalse(iterator.next());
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

    static IBooleanIterator valueOfEntries(final IGenericIterator<IBooleanEntry> values) {
        return new IBooleanIterator() {

            private final IGenericIterator<IBooleanEntry> iterator = values;

            @Override
            public boolean next() {
                return IBooleanEntry.unwrapEntryValue(iterator.next());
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
