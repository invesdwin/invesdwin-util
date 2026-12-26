package de.invesdwin.util.collections.iterable.skip;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.Arrays;
import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.iterable.WrapperCloseableIterable;
import de.invesdwin.util.collections.list.Lists;
import de.invesdwin.util.time.date.FDate;

//CHECKSTYLE:OFF
@NotThreadSafe
public class ATimeRangeSkippingIterableTest {
    //CHECKSTYLE:ON

    @Test
    public void reverseIteratorUsesReverseDelegateAndCorrectBounds() {
        final List<Integer> values = Arrays.asList(1, 2, 3, 5, 7);
        final ATimeRangeSkippingIterable<Integer> reverseCapable = new ATimeRangeSkippingIterable<Integer>(
                WrapperCloseableIterable.maybeWrap(values), new FDate(2L, 0), new FDate(5L, 0)) {
            @Override
            protected FDate extractEndTime(final Integer element) {
                return new FDate(element.longValue(), 0);
            }

            @Override
            protected String getName() {
                return "reverseCapable";
            }
        };
        Assertions.assertThat(Lists.toListWithoutHasNext(reverseCapable.reverseIterator()))
                .isEqualTo(Arrays.asList(5, 3, 2));
    }

    @Test
    public void reverseIteratorFallsBackToBufferedReverseForPlainDelegate() {
        final List<Integer> values = Arrays.asList(1, 2, 3, 5, 7);
        final ICloseableIterable<Integer> plainDelegate = new ICloseableIterable<Integer>() {
            @Override
            public ICloseableIterator<Integer> iterator() {
                return new ICloseableIterator<Integer>() {
                    private int index;

                    @Override
                    public boolean hasNext() {
                        return index < values.size();
                    }

                    @Override
                    public Integer next() {
                        return values.get(index++);
                    }

                    @Override
                    public void close() {}
                };
            }
        };
        final ATimeRangeSkippingIterable<Integer> reverseFallback = new ATimeRangeSkippingIterable<Integer>(
                plainDelegate, new FDate(2L, 0), new FDate(5L, 0)) {
            @Override
            protected FDate extractEndTime(final Integer element) {
                return new FDate(element.longValue(), 0);
            }

            @Override
            protected String getName() {
                return "reverseFallback";
            }
        };
        Assertions.assertThat(Lists.toListWithoutHasNext(reverseFallback.reverseIterator()))
                .isEqualTo(Arrays.asList(5, 3, 2));
    }

    @Test
    public void forwardIteratorKeepsAscendingOrderAndBounds() {
        final List<Integer> values = Arrays.asList(1, 2, 3, 5, 7);
        final ATimeRangeSkippingIterable<Integer> forward = new ATimeRangeSkippingIterable<Integer>(
                WrapperCloseableIterable.maybeWrap(values), new FDate(2L, 0), new FDate(5L, 0)) {
            @Override
            protected FDate extractEndTime(final Integer element) {
                return new FDate(element.longValue(), 0);
            }

            @Override
            protected String getName() {
                return "forward";
            }
        };
        final List<Integer> actual = new ArrayList<>();
        Lists.toListWithoutHasNext(forward.iterator(), actual);
        Assertions.assertThat(actual).isEqualTo(Arrays.asList(2, 3, 5));
    }
}
