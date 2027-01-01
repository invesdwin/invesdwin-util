package de.invesdwin.util.collections.iterable;

import java.util.NoSuchElementException;

import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleEntry;
import de.invesdwin.util.collections.array.large.IDoubleLargeArray;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.iterable.IDoubleIterable;
import de.invesdwin.util.collections.iterable.IDoubleIterator;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleEntry;
import de.invesdwin.util.math.decimal.Decimal;
import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
import it.unimi.dsi.fastutil.doubles.DoubleList;

public interface IDoubleIterable {

    IDoubleIterator iterator();

    /**
     * WARNING: Use the other version with expectedSize instead for better performance
     */
    @Deprecated
    default IDoubleLargeArray toArray() {
        try (IDoubleIterator iterator = iterator()) {
            final DoubleList list = new DoubleArrayList();
            while (iterator.hasNext()) {
                list.add(iterator.next());
            }
            return IDoubleLargeArray.newInstance(list.toDoubleArray());
        }
    }

    default IDoubleLargeArray toArray(final long expectedSize) {
        final IDoubleLargeArray array = IDoubleLargeArray.newInstance(expectedSize);
        return toArray(array);
    }

    default IDoubleLargeArray toArray(final IDoubleLargeArray array) {
        long count = 0;
        try (IDoubleIterator iterator = iterator()) {
            while (true) {
                //throw exception on arrayindexoutofbounds
                array.set(count, iterator.next());
                count++;
            }
        } catch (final NoSuchElementException e) {
            //end reached
        }
        if (count != array.size()) {
            //not enough data
            final IDoubleLargeArray subArray = array.slice(0, count);
            return subArray;
        } else {
            return array;
        }
    }

    default IDoubleLargeArray toArrayNull(final long expectedSize) {
        final IDoubleLargeArray array = IDoubleLargeArray.newInstance(expectedSize);
        return toArrayNull(array);
    }

    default IDoubleLargeArray toArrayNull(final IDoubleLargeArray array) {
        long count = 0;
        try (IDoubleIterator iterator = iterator()) {
            while (true) {
                //throw exception on arrayindexoutofbounds
                array.set(count, iterator.next());
                count++;
            }
        } catch (final NoSuchElementException e) {
            //end reached
        }
        if (count != array.size()) {
            //not enough data
            return null;
        } else {
            return array;
        }
    }

    default IDoubleLargeArray toArrayThrow(final long expectedSize) {
        final IDoubleLargeArray array = IDoubleLargeArray.newInstance(expectedSize);
        return toArrayThrow(array);
    }

    default IDoubleLargeArray toArrayThrow(final IDoubleLargeArray array) {
        long count = 0;
        try (IDoubleIterator iterator = iterator()) {
            while (true) {
                //throw exception on arrayindexoutofbounds
                array.set(count, iterator.next());
                count++;
            }
        } catch (final NoSuchElementException e) {
            //end reached
        }
        if (count != array.size()) {
            //not enough data
            throw new IllegalStateException(
                    "expected same amount of values: count=" + count + " expected=" + array.size());
        } else {
            return array;
        }
    }

    default IGenericIterable<Decimal> asDecimalCloseableIterable() {
        return new IGenericIterable<Decimal>() {
            @Override
            public IGenericIterator<Decimal> iterator() {
                return IDoubleIterable.this.iterator().asDecimalCloseableIterator();
            }
        };
    }

    default IGenericIterable<Double> asCloseableIterable() {
        return new IGenericIterable<Double>() {
            @Override
            public IGenericIterator<Double> iterator() {
                return IDoubleIterable.this.iterator().asCloseableIterator();
            }
        };
    }

    default IGenericIterable<Double> asGenericIterable() {
        return new IGenericIterable<Double>() {

            @Override
            public IGenericIterator<Double> iterator() {
                return IDoubleIterable.this.iterator().asGenericIterator();
            }
        };
    }

    static IGenericIterable<IDoubleEntry> valueOf(final IGenericIterable<IGenericHistoricalEntry<Double>> entries) {
        return new IGenericIterable<IDoubleEntry>() {

            @Override
            public IGenericIterator<IDoubleEntry> iterator() {
                return IGenericIterator.valueOfDouble(entries);
            }
        };
    }

    static IDoubleIterable valueOfValues(final IGenericIterable<Double> values) {
        return new IDoubleIterable() {

            @Override
            public IDoubleIterator iterator() {
                return IDoubleIterator.valueOfValues(values);
            }
        };
    }

    static IDoubleIterable valueOfEntries(final IGenericIterable<IDoubleEntry> entries) {
        return new IDoubleIterable() {

            @Override
            public IDoubleIterator iterator() {
                return IDoubleIterator.valueOfEntries(entries.iterator());
            }
        };
    }

}
