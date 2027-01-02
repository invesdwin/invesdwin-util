package de.invesdwin.util.collections.iterable;

import java.util.NoSuchElementException;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.array.large.IIntegerLargeArray;

@Immutable
final class IntegerIterableToArraySupport {

    private IntegerIterableToArraySupport() {}

    static long drain(final IIntegerIterable iterable, final IIntegerLargeArray array) {
        long count = 0;
        try (IIntegerIterator iterator = iterable.iterator()) {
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

}
