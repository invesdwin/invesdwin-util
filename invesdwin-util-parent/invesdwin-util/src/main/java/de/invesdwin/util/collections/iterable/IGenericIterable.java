package de.invesdwin.util.collections.iterable;

import java.util.List;
import java.util.NoSuchElementException;

import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerEntry;
import de.invesdwin.util.collections.Arrays;
import de.invesdwin.util.collections.array.large.IGenericLargeArray;
import de.invesdwin.util.collections.array.large.heap.HeapGenericLargeArray;
import de.invesdwin.util.collections.list.Lists;

public interface IGenericIterable<V> extends Iterable<V> {

    @Override
    IGenericIterator<V> iterator();

    @Deprecated
    default IGenericLargeArray<V> toGenericArray(final V[] emptyArray) {
        try (IGenericIterator<V> iterator = iterator()) {
            final List<V> list = Lists.toListWithoutHasNext(iterator.asCloseableIterator());
            return new HeapGenericLargeArray<V>(list.toArray(emptyArray));
        }
    }

    @Deprecated
    default IGenericLargeArray<V> toArray(final Class<V> type) {
        try (IGenericIterator<V> iterator = iterator()) {
            final List<V> list = Lists.toListWithoutHasNext(iterator.asCloseableIterator());
            return new HeapGenericLargeArray<V>(list.toArray(Arrays.getEmptyArray(type)));
        }
    }

    default IGenericLargeArray<V> toArray(final V[] emptyArray, final long expectedSize) {
        final IGenericLargeArray<V> array = IGenericLargeArray.newInstance(emptyArray, expectedSize);
        return toArray(array);
    }

    default IGenericLargeArray<V> toArray(final Class<V> type, final long expectedSize) {
        final IGenericLargeArray<V> array = IGenericLargeArray.newInstance(type, expectedSize);
        return toArray(array);
    }

    default IGenericLargeArray<V> toArray(final IGenericLargeArray<V> array) {
        long count = 0;
        try (IGenericIterator<V> iterator = iterator()) {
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
            final IGenericLargeArray<V> subArray = array.slice(0, count);
            return subArray;
        } else {
            return array;
        }
    }

    default IGenericLargeArray<V> toArrayNull(final V[] emptyArray, final long expectedSize) {
        final IGenericLargeArray<V> array = IGenericLargeArray.newInstance(emptyArray, expectedSize);
        return toArrayNull(array);
    }

    default IGenericLargeArray<V> toArrayNull(final Class<V> type, final long expectedSize) {
        final IGenericLargeArray<V> array = IGenericLargeArray.newInstance(type, expectedSize);
        return toArrayNull(array);
    }

    default IGenericLargeArray<V> toArrayNull(final IGenericLargeArray<V> array) {
        long count = 0;
        try (IGenericIterator<V> iterator = iterator()) {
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

    default IGenericLargeArray<V> toArrayThrow(final V[] emptyArray, final long expectedSize) {
        final IGenericLargeArray<V> array = IGenericLargeArray.newInstance(emptyArray, expectedSize);
        return toArrayThrow(array);
    }

    default IGenericLargeArray<V> toArrayThrow(final Class<V> type, final long expectedSize) {
        final IGenericLargeArray<V> array = IGenericLargeArray.newInstance(type, expectedSize);
        return toArrayThrow(array);
    }

    default IGenericLargeArray<V> toArrayThrow(final IGenericLargeArray<V> array) {
        long count = 0;
        try (IGenericIterator<V> iterator = iterator()) {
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

    default IGenericIterable<V> asCloseableIterable() {
        return this;
    }

    static IGenericIterable<IGenericHistoricalEntry<Double>> valueOfDouble(final IGenericIterable<IDoubleEntry> doubleEntries) {
        return new IGenericIterable<IGenericHistoricalEntry<Double>>() {
            @Override
            public IGenericIterator<IGenericHistoricalEntry<Double>> iterator() {
                return IGenericIterator.valueOfDouble(doubleEntries.iterator());
            }
        };
    }

    static IGenericIterable<IGenericHistoricalEntry<Integer>> valueOfInteger(
            final IGenericIterable<IIntegerEntry> doubleEntries) {
        return new IGenericIterable<IGenericHistoricalEntry<Integer>>() {
            @Override
            public IGenericIterator<IGenericHistoricalEntry<Integer>> iterator() {
                return IGenericIterator.valueOfInteger(doubleEntries.iterator());
            }
        };
    }

    static <V> IGenericIterable<IGenericHistoricalEntry<V>> valueOf(final IGenericIterable<IGenericHistoricalEntry<V>> entries) {
        return new IGenericIterable<IGenericHistoricalEntry<V>>() {

            @Override
            public IGenericIterator<IGenericHistoricalEntry<V>> iterator() {
                return IGenericIterator.valueOf(entries.iterator());
            }
        };
    }

    static <V> IGenericIterable<V> valueOfValues(final IGenericIterable<V> values) {
        return new IGenericIterable<V>() {

            @Override
            public IGenericIterator<V> iterator() {
                return IGenericIterator.valueOfValues(values.iterator());
            }
        };
    }

    static <V> IGenericIterable<V> valueOfEntries(final IGenericIterable<IGenericHistoricalEntry<V>> entries) {
        return new IGenericIterable<V>() {

            @Override
            public IGenericIterator<V> iterator() {
                return IGenericIterator.valueOfEntries(entries.iterator());
            }
        };
    }

    static IGenericIterable<IGenericHistoricalEntry<Boolean>> valueOfBoolean(
            final IGenericIterable<IBooleanEntry> booleanEntries) {
        return new IGenericIterable<IGenericHistoricalEntry<Boolean>>() {
            @Override
            public IGenericIterator<IGenericHistoricalEntry<Boolean>> iterator() {
                return IGenericIterator.valueOfBoolean(booleanEntries.iterator());
            }
        };
    }

}
