package de.invesdwin.util.collections.iterable.collection;

import java.util.ArrayList;
import de.invesdwin.util.collections.Arrays;
import java.util.LinkedList;
import java.util.List;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.delegate.unmodifiable.ConcatenatedUnmodifiableList;
import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.iterable.WrapperCloseableIterable;
import de.invesdwin.util.error.FastNoSuchElementException;

@NotThreadSafe
public class ListCloseableIterableTest {

    private static <E> List<E> collect(final ICloseableIterator<E> iterator) {
        final List<E> result = new ArrayList<E>();
        try {
            while (iterator.hasNext()) {
                result.add(iterator.next());
            }
            return result;
        } finally {
            iterator.close();
        }
    }

    @Test
    public void testForwardAndReverseRanges() {
        final List<String> list = new ArrayList<String>(Arrays.asList("a", "b", "c", "d"));
        final ListCloseableIterable<String> iterable = new ListCloseableIterable<String>(list);
        Assertions.assertThat(iterable.iterator()).isInstanceOf(RandomAccessListCloseableIterator.class);
        Assertions.assertThat(iterable.iterator(1, 2)).isInstanceOf(RandomAccessListCloseableIterator.class);
        Assertions.assertThat(collect(iterable.iterator())).isEqualTo(Arrays.asList("a", "b", "c", "d"));
        Assertions.assertThat(collect(iterable.iterator(1, 2))).isEqualTo(Arrays.asList("b", "c"));
        Assertions.assertThat(collect(iterable.reverseIterator())).isEqualTo(Arrays.asList("d", "c", "b", "a"));
        Assertions.assertThat(collect(iterable.reverseIterator(2, 1))).isEqualTo(Arrays.asList("c", "b"));

        Assertions.assertThat(collect(new ReverseListCloseableIterator<String>(list)))
                .isEqualTo(Arrays.asList("d", "c", "b", "a"));
        Assertions.assertThat(collect(ReverseListCloseableIterator.fromToInclusive(list, 1, 2)))
                .isEqualTo(Arrays.asList("c", "b"));
        Assertions.assertThat(collect(ReverseListCloseableIterator.fromToExclusive(list, 1, 3)))
                .isEqualTo(Arrays.asList("c", "b"));

        final Integer[] array = { 1, 2, 3, 4 };
        Assertions.assertThat(collect(new ReverseArrayCloseableIterator<Integer>(array)))
                .isEqualTo(Arrays.asList(4, 3, 2, 1));
        Assertions.assertThat(collect(ReverseArrayCloseableIterator.fromToInclusive(array, 1, 2)))
                .isEqualTo(Arrays.asList(3, 2));
        Assertions.assertThat(collect(ReverseArrayCloseableIterator.fromToExclusive(array, 1, 3)))
                .isEqualTo(Arrays.asList(3, 2));
    }

    @Test
    public void testReverseToListAppendsInReverseOrder() {
        final List<String> list = new ArrayList<String>(Arrays.asList("a", "b", "c", "d"));
        final ReverseListCloseableIterator<String> iterator = new ReverseListCloseableIterator<String>(list);
        Assertions.assertThat(iterator.toList()).isEqualTo(Arrays.asList("d", "c", "b", "a"));

        final List<String> target = new ArrayList<String>(Arrays.asList("x"));
        new ReverseListCloseableIterator<String>(list).toList(target);
        Assertions.assertThat(target).isEqualTo(Arrays.asList("x", "d", "c", "b", "a"));
    }

    @Test
    public void testNonRandomAccessListNeverUsesIndexedGet() {
        final LinkedList<Integer> linked = new LinkedList<Integer>() {
            @Override
            public Integer get(final int index) {
                throw new AssertionError("indexed get called on non-RandomAccess list");
            }
        };
        linked.add(1);
        linked.add(2);
        linked.add(3);

        final ListCloseableIterable<Integer> iterable = new ListCloseableIterable<Integer>(linked);
        Assertions.assertThat(iterable.iterator()).isInstanceOf(ListIteratorCloseableIterator.class);
        Assertions.assertThat(iterable.iterator(0, 1)).isInstanceOf(ListIteratorCloseableIterator.class);
        Assertions.assertThat(collect(iterable.iterator())).isEqualTo(Arrays.asList(1, 2, 3));
        Assertions.assertThat(collect(iterable.reverseIterator())).isEqualTo(Arrays.asList(3, 2, 1));
        Assertions.assertThat(collect(iterable.iterator(0, 1))).isEqualTo(Arrays.asList(1, 2));
        Assertions.assertThat(collect(iterable.reverseIterator(2, 1))).isEqualTo(Arrays.asList(3, 2));
        Assertions.assertThat(collect(WrapperCloseableIterable.maybeWrap(linked).iterator()))
                .isEqualTo(Arrays.asList(1, 2, 3));
    }

    @Test
    public void testConcatenatedUnmodifiableListDelegatesThroughChildIterators() {
        final List<Integer> first = new LinkedList<Integer>() {
            @Override
            public Integer get(final int index) {
                throw new AssertionError("indexed get called on first linked child");
            }
        };
        first.add(1);
        first.add(2);
        final List<Integer> second = new LinkedList<Integer>() {
            @Override
            public Integer get(final int index) {
                throw new AssertionError("indexed get called on second linked child");
            }
        };
        second.add(3);
        second.add(4);
        final ConcatenatedUnmodifiableList<Integer> concatenated = new ConcatenatedUnmodifiableList<Integer>(first,
                second);
        final ListCloseableIterable<Integer> iterable = new ListCloseableIterable<Integer>(concatenated);
        Assertions.assertThat(iterable.iterator()).isInstanceOf(ListIteratorCloseableIterator.class);
        Assertions.assertThat(collect(iterable.iterator())).isEqualTo(Arrays.asList(1, 2, 3, 4));
        Assertions.assertThat(collect(iterable.iterator(1, 2))).isEqualTo(Arrays.asList(2, 3));
        Assertions.assertThat(collect(WrapperCloseableIterable.maybeWrap(concatenated).iterator()))
                .isEqualTo(Arrays.asList(1, 2, 3, 4));
    }

    @Test
    public void testTerminalNextIsStackless() {
        final RandomAccessListCloseableIterator<String> empty = new RandomAccessListCloseableIterator<String>(
                new ArrayList<String>(0));
        Assertions.assertThat(empty.hasNext()).isFalse();
        FastNoSuchElementException caught = null;
        try {
            empty.next();
        } catch (final FastNoSuchElementException e) {
            caught = e;
        }
        Assertions.assertThat(caught).isNotNull();
        Assertions.assertThat(caught.getStackTrace().length).isEqualTo(0);
    }

    @Test
    public void testRandomAccessIteratorRejectsLinkedLists() {
        final List<String> linked = new LinkedList<String>(Arrays.asList("a"));
        Assertions.assertThatThrownBy(() -> new RandomAccessListCloseableIterator<String>(linked))
                .isInstanceOf(IllegalArgumentException.class);
        Assertions.assertThatThrownBy(() -> new RandomAccessListCloseableIterator<String>(linked, 0, 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    public void testShrunkListFailsLoudlyInsteadOfReturningPartialEnd() {
        final ArrayList<String> list = new ArrayList<String>(Arrays.asList("a", "b", "c"));
        final RandomAccessListCloseableIterator<String> iterator = new RandomAccessListCloseableIterator<String>(
                list);
        list.remove(2);
        Assertions.assertThat(iterator.next()).isEqualTo("a");
        Assertions.assertThat(iterator.next()).isEqualTo("b");
        Assertions.assertThatThrownBy(() -> iterator.next()).isInstanceOf(IndexOutOfBoundsException.class);
    }

}
