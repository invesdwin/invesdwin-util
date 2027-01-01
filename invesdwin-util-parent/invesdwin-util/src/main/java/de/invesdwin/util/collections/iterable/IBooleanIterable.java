package de.invesdwin.util.collections.iterable;

import java.util.NoSuchElementException;

import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanEntry;
import de.invesdwin.util.collections.array.large.IBooleanLargeArray;
import de.invesdwin.util.collections.array.large.bitset.ILargeBitSet;
import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.iterable.IBooleanIterable;
import de.invesdwin.util.collections.iterable.IBooleanIterator;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanEntry;
import de.invesdwin.util.math.Booleans;
import de.invesdwin.util.math.decimal.Decimal;
import de.invesdwin.util.streams.buffer.bytes.ByteBuffers;

public interface IBooleanIterable {

    IBooleanIterator iterator();

    /**
     * WARNING: Use the other version with expectedSize instead for better performance
     */
    @Deprecated
    default IBooleanLargeArray toArray() {
        try (IBooleanIterator iterator = iterator()) {
            final boolean[] array = Booleans.checkedCastVector(iterator.asCloseableIterator());
            return IBooleanLargeArray.newInstance(array);
        }
    }

    default IBooleanLargeArray toArray(final long expectedSize) {
        final IBooleanLargeArray array = IBooleanLargeArray.newInstance(expectedSize);
        return toArray(array);
    }

    default IBooleanLargeArray toArray(final IBooleanLargeArray array) {
        long count = 0;
        try (IBooleanIterator iterator = iterator()) {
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
        long count = 0;
        try (IBooleanIterator iterator = iterator()) {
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

    default IBooleanLargeArray toArrayThrow(final long expectedSize) {
        final IBooleanLargeArray array = IBooleanLargeArray.newInstance(expectedSize);
        return toArrayThrow(array);
    }

    default IBooleanLargeArray toArrayThrow(final IBooleanLargeArray array) {
        long count = 0;
        try (IBooleanIterator iterator = iterator()) {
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
        long count = 0;
        try (IBooleanIterator iterator = iterator()) {
            while (true) {
                //throw exception on arrayindexoutofbounds
                if (iterator.next()) {
                    array.add(count);
                }
                count++;
            }
        } catch (final NoSuchElementException e) {
            //end reached
        }
        //        if (count != expectedSize) {
        // not enough data
        //            return array; //bitset does not have a size limit anyway, everything above count is false
        //        } else {
        return array;
        //        }
    }

    default ILargeBitSet toBitSetNull(final long expectedSize) {
        final ILargeBitSet array = ILockCollectionFactory.getInstance(false).large().newBitSet(expectedSize);
        return toBitSetNull(array);
    }

    default ILargeBitSet toBitSetNull(final ILargeBitSet array) {
        long count = 0;
        try (IBooleanIterator iterator = iterator()) {
            while (true) {
                //throw exception on arrayindexoutofbounds
                if (iterator.next()) {
                    array.add(count);
                }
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

    default ILargeBitSet toBitSetThrow(final long expectedSize) {
        final ILargeBitSet array = ILockCollectionFactory.getInstance(false).large().newBitSet(expectedSize);
        return toBitSetThrow(array);
    }

    default ILargeBitSet toBitSetThrow(final ILargeBitSet array) {
        long count = 0;
        try (IBooleanIterator iterator = iterator()) {
            while (true) {
                //throw exception on arrayindexoutofbounds
                if (iterator.next()) {
                    array.add(count);
                }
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

    default IGenericIterable<Boolean> asGenericIterable() {
        return new IGenericIterable<Boolean>() {

            @Override
            public IGenericIterator<Boolean> iterator() {
                return IBooleanIterable.this.iterator().asGenericIterator();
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
