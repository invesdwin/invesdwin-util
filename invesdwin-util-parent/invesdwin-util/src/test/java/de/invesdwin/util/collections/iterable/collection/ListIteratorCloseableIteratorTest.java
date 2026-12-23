package de.invesdwin.util.collections.iterable.collection;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.Arrays;
import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.error.FastNoSuchElementException;

@NotThreadSafe
public class ListIteratorCloseableIteratorTest {

    private static final class RecordingIterator implements ICloseableIterator<Integer> {

        private final Iterator<Integer> delegate;
        private int closeCount;

        private RecordingIterator(final Iterator<Integer> delegate) {
            this.delegate = delegate;
        }

        @Override
        public boolean hasNext() {
            return delegate.hasNext();
        }

        @Override
        public Integer next() {
            return delegate.next();
        }

        @Override
        public void remove() {
            delegate.remove();
        }

        @Override
        public void close() {
            closeCount++;
        }

    }

    private static LinkedList<Integer> linkedWithoutIndexedGet(final Integer... values) {
        final LinkedList<Integer> linked = new LinkedList<Integer>() {
            @Override
            public Integer get(final int index) {
                throw new AssertionError("indexed get must not be called on a linked list");
            }
        };
        for (final Integer value : values) {
            linked.add(value);
        }
        return linked;
    }

    private static <E> List<E> drain(final ListIteratorCloseableIterator<E> iterator) {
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
    public void unboundedAndBoundedTraversalDelegateToChildIterator() {
        final LinkedList<Integer> linked = linkedWithoutIndexedGet(1, 2, 3);
        Assertions.assertThat(drain(new ListIteratorCloseableIterator<Integer>(linked)))
                .isEqualTo(Arrays.asList(1, 2, 3));
        Assertions.assertThat(drain(new ListIteratorCloseableIterator<Integer>(linked, 1, 2)))
                .isEqualTo(Arrays.asList(2, 3));
        Assertions.assertThat(drain(new ListIteratorCloseableIterator<Integer>(linked, 1, 0)))
                .isEqualTo(Arrays.<Integer>asList());

        final ListIteratorCloseableIterator<Integer> bounded = new ListIteratorCloseableIterator<Integer>(linked, 0,
                2);
        Assertions.assertThat(bounded.next()).isEqualTo(1);
        Assertions.assertThat(bounded.next()).isEqualTo(2);
        Assertions.assertThat(bounded.hasNext()).isFalse();
        Assertions.assertThatThrownBy(() -> bounded.next()).isInstanceOf(FastNoSuchElementException.class);
    }

    @Test
    public void terminalAndClosedNextThrowStackless() {
        final ListIteratorCloseableIterator<Integer> iterator = new ListIteratorCloseableIterator<Integer>(
                new ArrayList<Integer>(Arrays.asList(1)));
        iterator.close();
        Assertions.assertThat(iterator.hasNext()).isFalse();
        FastNoSuchElementException caught = null;
        try {
            iterator.next();
        } catch (final FastNoSuchElementException e) {
            caught = e;
        }
        Assertions.assertThat(caught).isNotNull();
        Assertions.assertThat(caught.getStackTrace().length).isEqualTo(0);
    }

    @Test
    public void concatenatedChildIteratorsTraverseInOrder() {
        final ListIteratorCloseableIterator<Integer> iterator = new ListIteratorCloseableIterator<Integer>(
                Arrays.asList(1, 2).iterator(), Arrays.asList(3, 4).iterator());
        Assertions.assertThat(drain(iterator)).isEqualTo(Arrays.asList(1, 2, 3, 4));
        Assertions.assertThat(iterator.hasNext()).isFalse();
        Assertions.assertThatThrownBy(() -> iterator.remove()).isInstanceOf(UnsupportedOperationException.class);
        Assertions.assertThat(drain(new ListIteratorCloseableIterator<Integer>(Arrays.<Integer>asList().iterator(),
                Arrays.asList(1).iterator()))).isEqualTo(Arrays.asList(1));
    }

    @Test
    public void concatenatedEmptyChildrenStillTraverseAndTerminalNextIsStackless() {
        final ListIteratorCloseableIterator<Integer> exhausted = new ListIteratorCloseableIterator<Integer>(
                Arrays.<Integer>asList().iterator(), Arrays.<Integer>asList().iterator());
        Assertions.assertThat(exhausted.hasNext()).isFalse();
        FastNoSuchElementException caught = null;
        try {
            exhausted.next();
        } catch (final FastNoSuchElementException e) {
            caught = e;
        }
        Assertions.assertThat(caught).isNotNull();
        Assertions.assertThat(caught.getStackTrace().length).isEqualTo(0);
    }

    @Test
    public void concatenatedCloseStopsTraversalAndClosesCloseableChildrenOnce() {
        final RecordingIterator first = new RecordingIterator(Arrays.asList(1, 2).iterator());
        final RecordingIterator second = new RecordingIterator(Arrays.asList(3).iterator());
        final ListIteratorCloseableIterator<Integer> iterator = new ListIteratorCloseableIterator<Integer>(first, second);
        Assertions.assertThat(iterator.next()).isEqualTo(1);
        iterator.close();
        iterator.close();
        Assertions.assertThat(iterator.hasNext()).isFalse();
        Assertions.assertThat(first.closeCount).isEqualTo(1);
        Assertions.assertThat(second.closeCount).isEqualTo(1);
        Assertions.assertThatThrownBy(() -> iterator.next()).isInstanceOf(FastNoSuchElementException.class);
    }

    @Test
    public void toListMaterializesBoundedAndRemainingElementsAndCloses() {
        final LinkedList<Integer> linked = linkedWithoutIndexedGet(1, 2, 3, 4);
        final ListIteratorCloseableIterator<Integer> bounded = new ListIteratorCloseableIterator<Integer>(linked, 1,
                2);
        Assertions.assertThat(bounded.toList()).isEqualTo(Arrays.asList(2, 3));
        Assertions.assertThat(bounded.hasNext()).isFalse();

        final ListIteratorCloseableIterator<Integer> unbounded = new ListIteratorCloseableIterator<Integer>(linked);
        Assertions.assertThat(unbounded.next()).isEqualTo(1);
        final List<Integer> target = new ArrayList<Integer>(Arrays.asList(0));
        Assertions.assertThat(unbounded.toList(target)).isEqualTo(Arrays.asList(0, 2, 3, 4));
        Assertions.assertThat(unbounded.hasNext()).isFalse();

        final ListIteratorCloseableIterator<Integer> concatenated = new ListIteratorCloseableIterator<Integer>(
                Arrays.asList(1, 2).iterator(), Arrays.asList(3).iterator());
        Assertions.assertThat(concatenated.toList()).isEqualTo(Arrays.asList(1, 2, 3));
        Assertions.assertThat(concatenated.hasNext()).isFalse();
    }

    @Test
    public void invalidBoundedRangeFailsLoudly() {
        final List<Integer> list = new ArrayList<Integer>(Arrays.asList(1, 2));
        Assertions.assertThatThrownBy(() -> new ListIteratorCloseableIterator<Integer>(list, -1, 1))
                .isInstanceOf(IllegalArgumentException.class);
        Assertions.assertThatThrownBy(() -> new ListIteratorCloseableIterator<Integer>(list, 0, -1))
                .isInstanceOf(IllegalArgumentException.class);
        Assertions.assertThatThrownBy(() -> new ListIteratorCloseableIterator<Integer>(list, 1, 2))
                .isInstanceOf(IllegalArgumentException.class);
    }

}
