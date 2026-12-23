package de.invesdwin.util.collections.iterable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.Arrays;
import de.invesdwin.util.error.FastNoSuchElementException;

@NotThreadSafe
public class ConcatenatedCloseableIteratorTest {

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

    private static List<Integer> drain(final ConcatenatedCloseableIterator<Integer> iterator) {
        final List<Integer> result = new ArrayList<Integer>();
        while (iterator.hasNext()) {
            result.add(iterator.next());
        }
        return result;
    }

    @Test
    public void traversesFirstThenSecondChildIterator() {
        final ConcatenatedCloseableIterator<Integer> iterator = new ConcatenatedCloseableIterator<Integer>(
                Arrays.asList(1, 2).iterator(), Arrays.asList(3, 4).iterator());
        Assertions.assertThat(drain(iterator)).isEqualTo(Arrays.asList(1, 2, 3, 4));
        Assertions.assertThat(iterator.hasNext()).isFalse();
        Assertions.assertThatThrownBy(() -> iterator.remove()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    public void emptyChildrenStillTraverseAndTerminalNextIsStackless() {
        final ConcatenatedCloseableIterator<Integer> iterator = new ConcatenatedCloseableIterator<Integer>(
                Arrays.<Integer>asList().iterator(), Arrays.asList(1).iterator());
        Assertions.assertThat(drain(iterator)).isEqualTo(Arrays.asList(1));
        final ConcatenatedCloseableIterator<Integer> exhausted = new ConcatenatedCloseableIterator<Integer>(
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
    public void closeStopsTraversalAndClosesCloseableChildrenOnce() {
        final RecordingIterator first = new RecordingIterator(Arrays.asList(1, 2).iterator());
        final RecordingIterator second = new RecordingIterator(Arrays.asList(3).iterator());
        final ConcatenatedCloseableIterator<Integer> iterator = new ConcatenatedCloseableIterator<Integer>(first, second);
        Assertions.assertThat(iterator.next()).isEqualTo(1);
        iterator.close();
        iterator.close();
        Assertions.assertThat(iterator.hasNext()).isFalse();
        Assertions.assertThat(first.closeCount).isEqualTo(1);
        Assertions.assertThat(second.closeCount).isEqualTo(1);
        Assertions.assertThatThrownBy(() -> iterator.next()).isInstanceOf(FastNoSuchElementException.class);
    }

}
