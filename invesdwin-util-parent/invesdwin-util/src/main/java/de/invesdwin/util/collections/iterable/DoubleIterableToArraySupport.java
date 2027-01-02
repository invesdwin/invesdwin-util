package de.invesdwin.util.collections.iterable;

import java.util.NoSuchElementException;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.array.large.IDoubleLargeArray;

@Immutable
final class DoubleIterableToArraySupport {

    private DoubleIterableToArraySupport() {}

    static long drain(final IDoubleIterable iterable, final IDoubleLargeArray array) {
        long count = 0;
        try (IDoubleIterator iterator = iterable.iterator()) {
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
