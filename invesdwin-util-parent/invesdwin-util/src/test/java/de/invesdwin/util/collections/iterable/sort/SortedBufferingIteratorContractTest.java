package de.invesdwin.util.collections.iterable.sort;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.Arrays;
import de.invesdwin.util.collections.iterable.WrapperCloseableIterable;
import de.invesdwin.util.collections.list.Lists;
import de.invesdwin.util.error.FastNoSuchElementException;
import de.invesdwin.util.lang.comparator.IComparator;
import de.invesdwin.util.math.Integers;

@NotThreadSafe
public class SortedBufferingIteratorContractTest {

    @Test
    public void testHasNextDoesNotConsumeElements() {
        final List<Integer> input = Arrays.asList(3, 1, 2, 0);
        final IComparator comparator = Integers.COMPARATOR.asAscending().asNotNullSafe();
        final SortedBufferingIterator<Integer> iterator = new SortedBufferingIterator<Integer>(
                WrapperCloseableIterable.maybeWrap(input).iterator(), comparator, 3);
        Assertions.assertThat(iterator.hasNext()).isTrue();
        Assertions.assertThat(iterator.hasNext()).isTrue();
        final List<Integer> guarded = new ArrayList<Integer>();
        while (iterator.hasNext()) {
            guarded.add(iterator.next());
        }
        Assertions.assertThat(guarded).isEqualTo(Arrays.asList(0, 1, 2, 3));

        final SortedBufferingIterator<Integer> drain = new SortedBufferingIterator<Integer>(
                WrapperCloseableIterable.maybeWrap(input).iterator(), comparator, 3);
        final List<Integer> drained = new ArrayList<Integer>();
        final List<Integer> withoutHasNext = Lists.toListWithoutHasNext(
                new SortedBufferingIterable<Integer>(WrapperCloseableIterable.maybeWrap(input), comparator, 3));
        while (true) {
            try {
                drained.add(drain.next());
            } catch (final FastNoSuchElementException e) {
                break;
            }
        }
        Assertions.assertThat(withoutHasNext).isEqualTo(Arrays.asList(0, 1, 2, 3));
        Assertions.assertThat(drained).isEqualTo(Arrays.asList(0, 1, 2, 3));
    }

}
