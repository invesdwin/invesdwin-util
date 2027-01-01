package de.invesdwin.util.collections.iterable;

import java.util.NoSuchElementException;

import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerEntry;
import de.invesdwin.util.collections.array.large.IIntegerLargeArray;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.iterable.IIntegerIterable;
import de.invesdwin.util.collections.iterable.IIntegerIterator;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerEntry;
import de.invesdwin.util.math.decimal.Decimal;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;

public interface IIntegerIterable {

    IIntegerIterator iterator();

    /**
     * WARNING: Use the other version with expectedSize instead for better performance
     */
    @Deprecated
    default IIntegerLargeArray toArray() {
        try (IIntegerIterator iterator = iterator()) {
            final IntList list = new IntArrayList();
            while (iterator.hasNext()) {
                list.add(iterator.next());
            }
            return IIntegerLargeArray.newInstance(list.toIntArray());
        }
    }

    default IIntegerLargeArray toArray(final long expectedSize) {
        final IIntegerLargeArray array = IIntegerLargeArray.newInstance(expectedSize);
        return toArray(array);
    }

    default IIntegerLargeArray toArray(final IIntegerLargeArray array) {
        long count = 0;
        try (IIntegerIterator iterator = iterator()) {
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
            final IIntegerLargeArray subArray = array.slice(0, count);
            return subArray;
        } else {
            return array;
        }
    }

    default IIntegerLargeArray toArrayNull(final long expectedSize) {
        final IIntegerLargeArray array = IIntegerLargeArray.newInstance(expectedSize);
        return toArrayNull(array);
    }

    default IIntegerLargeArray toArrayNull(final IIntegerLargeArray array) {
        long count = 0;
        try (IIntegerIterator iterator = iterator()) {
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

    default IIntegerLargeArray toArrayThrow(final long expectedSize) {
        final IIntegerLargeArray array = IIntegerLargeArray.newInstance(expectedSize);
        return toArrayThrow(array);
    }

    default IIntegerLargeArray toArrayThrow(final IIntegerLargeArray array) {
        long count = 0;
        try (IIntegerIterator iterator = iterator()) {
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
                return IIntegerIterable.this.iterator().asDecimalCloseableIterator();
            }
        };
    }

    default IGenericIterable<Integer> asCloseableIterable() {
        return new IGenericIterable<Integer>() {
            @Override
            public IGenericIterator<Integer> iterator() {
                return IIntegerIterable.this.iterator().asCloseableIterator();
            }
        };
    }

    default IGenericIterable<Integer> asGenericIterable() {
        return new IGenericIterable<Integer>() {

            @Override
            public IGenericIterator<Integer> iterator() {
                return IIntegerIterable.this.iterator().asGenericIterator();
            }
        };
    }

    static IIntegerIterable valueOfValues(final IGenericIterable<Integer> values) {
        return new IIntegerIterable() {

            @Override
            public IIntegerIterator iterator() {
                return IIntegerIterator.valueOfValues(values);
            }
        };
    }

    static IIntegerIterable valueOfEntries(final IGenericIterable<IIntegerEntry> entries) {
        return new IIntegerIterable() {

            @Override
            public IIntegerIterator iterator() {
                return IIntegerIterator.valueOfEntries(entries.iterator());
            }
        };
    }

}
