package de.invesdwin.util.collections.iterable;

import java.util.NoSuchElementException;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.array.large.IBooleanLargeArray;
import de.invesdwin.util.collections.array.large.bitset.ILargeBitSet;

@Immutable
final class BooleanIterableToArraySupport {

    private BooleanIterableToArraySupport() {}

    static long drain(final IBooleanIterable iterable, final IBooleanLargeArray array) {
        long count = 0;
        try (IBooleanIterator iterator = iterable.iterator()) {
            while (true) {
                //throw exception on arrayindexoutofbounds
                array.set(count, iterator.next());
                count++;
            }
        } catch (final NoSuchElementException e) {
            //end reached
        }
        return count;
    }

    static long drainToBitSet(final IBooleanIterable iterable, final ILargeBitSet array) {
        long count = 0;
        try (IBooleanIterator iterator = iterable.iterator()) {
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
        return count;
    }

}
