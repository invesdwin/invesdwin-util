package de.invesdwin.util.collections.iterable;

import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanEntry;
import de.invesdwin.util.collections.array.large.IBooleanLargeArray;
import de.invesdwin.util.collections.array.large.bitset.ILargeBitSet;
import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.math.decimal.Decimal;
import it.unimi.dsi.fastutil.booleans.BooleanArrayList;
import it.unimi.dsi.fastutil.booleans.BooleanList;
import de.invesdwin.util.streams.buffer.bytes.ByteBuffers;

public interface IBooleanIterable {

    IBooleanIterator iterator();

    /**
     * WARNING: Use the other version with expectedSize instead for better performance
     */
    @Deprecated
    default IBooleanLargeArray toArray() {
        try (IBooleanIterator iterator = iterator()) {
            final BooleanList list = new BooleanArrayList();
            while (iterator.hasNext()) {
                list.add(iterator.next());
            }
            return IBooleanLargeArray.newInstance(list.toBooleanArray());
        }
    }

    default IBooleanLargeArray toArray(final long expectedSize) {
        final IBooleanLargeArray array = IBooleanLargeArray.newInstance(expectedSize);
        return toArray(array);
    }

    default IBooleanLargeArray toArray(final IBooleanLargeArray array) {
        final long count = BooleanIterableToArraySupport.drain(this, array);
        if (count != array.size()) {
            //not enough data
            final IBooleanLargeArray subArray = array.slice(0, count);
            return subArray;
        } else {
            return array;
        }
    }

    default IBooleanLargeArray toArrayNull(final long expectedSize) {
        final IBooleanLargeArray array = IBooleanLargeArray.newInstance(expectedSize);
        return toArrayNull(array);
    }

    default IBooleanLargeArray toArrayNull(final IBooleanLargeArray array) {
        final long count = BooleanIterableToArraySupport.drain(this, array);
        if (count != array.size()) {
            //not enough data
            return null;
        } else {
            return array;
        }
    }

    default IBooleanLargeArray toArrayThrow(final long expectedSize) {
        final IBooleanLargeArray array = IBooleanLargeArray.newInstance(expectedSize);
        return toArrayThrow(array);
    }

    default IBooleanLargeArray toArrayThrow(final IBooleanLargeArray array) {
        final long count = BooleanIterableToArraySupport.drain(this, array);
        if (count != array.size()) {
            //not enough data
            throw new IllegalStateException(
                    "expected same amount of values: count=" + count + " expected=" + array.size());
        } else {
            return array;
        }
    }

    /**
     * WARNING: Use the other version with expectedSize instead for better performance
     */
    @Deprecated
    default ILargeBitSet toBitSet() {
        final ILargeBitSet array = ILockCollectionFactory.getInstance(false)
                .large().newBitSet(ByteBuffers.EXPANDABLE_LENGTH);
        return toBitSet(array);
    }

    default ILargeBitSet toBitSet(final long expectedSize) {
        final ILargeBitSet array = ILockCollectionFactory.getInstance(false).large().newBitSet(expectedSize);
        return toBitSet(array);
    }

    default ILargeBitSet toBitSet(final ILargeBitSet array) {
        BooleanIterableToArraySupport.drainToBitSet(this, array);
        return array;
    }

    default ILargeBitSet toBitSetNull(final long expectedSize) {
        final ILargeBitSet array = ILockCollectionFactory.getInstance(false).large().newBitSet(expectedSize);
        return toBitSetNull(array);
    }

    default ILargeBitSet toBitSetNull(final ILargeBitSet array) {
        final long count = BooleanIterableToArraySupport.drainToBitSet(this, array);
        if (count != array.size()) {
            //not enough data
            return null;
        } else {
            return array;
        }
    }

    default ILargeBitSet toBitSetThrow(final long expectedSize) {
        final ILargeBitSet array = ILockCollectionFactory.getInstance(false).large().newBitSet(expectedSize);
        return toBitSetThrow(array);
    }

    default ILargeBitSet toBitSetThrow(final ILargeBitSet array) {
        final long count = BooleanIterableToArraySupport.drainToBitSet(this, array);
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
                return IBooleanIterable.this.iterator().asDecimalCloseableIterator();
            }
        };
    }

    default IGenericIterable<Boolean> asCloseableIterable() {
        return new IGenericIterable<Boolean>() {
            @Override
            public IGenericIterator<Boolean> iterator() {
                return IBooleanIterable.this.iterator().asCloseableIterator();
            }
        };
    }

    static IBooleanIterable valueOfValues(final IGenericIterable<Boolean> values) {
        return new IBooleanIterable() {

            @Override
            public IBooleanIterator iterator() {
                return IBooleanIterator.valueOfValues(values);
            }
        };
    }

    static IBooleanIterable valueOfEntries(final IGenericIterable<IBooleanEntry> entries) {
        return new IBooleanIterable() {

            @Override
            public IBooleanIterator iterator() {
                return IBooleanIterator.valueOfEntries(entries.iterator());
            }
        };
    }

}
