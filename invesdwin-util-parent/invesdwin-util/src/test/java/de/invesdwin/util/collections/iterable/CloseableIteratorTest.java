package de.invesdwin.util.collections.iterable;

import java.util.NoSuchElementException;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.error.FastNoSuchElementException;
import de.invesdwin.util.lang.string.description.TextDescription;

@NotThreadSafe
public class CloseableIteratorTest {

    private static final TextDescription NAME = new TextDescription("ACloseableIteratorTest");

    public static class FailingIterator extends ACloseableIterator<Integer> {
        private final boolean returnNull;
        private final boolean plainNoSuchElement;
        private int remaining;
        private boolean innerClosed;

        public FailingIterator(final boolean returnNull, final boolean plainNoSuchElement) {
            super(NAME);
            this.returnNull = returnNull;
            this.plainNoSuchElement = plainNoSuchElement;
            this.remaining = 1;
        }

        @Override
        protected boolean innerHasNext() {
            return remaining > 0;
        }

        @Override
        protected Integer innerNext() {
            if (plainNoSuchElement) {
                //CHECKSTYLE:OFF - this cell deliberately supplies the stack-filling JDK exception to pin conversion
                throw new NoSuchElementException("plain");
                //CHECKSTYLE:ON
            }
            if (returnNull) {
                return null;
            }
            remaining--;
            return 42;
        }

        @Override
        protected void innerClose() {
            innerClosed = true;
            remaining = 0;
        }

        public boolean isInnerClosed() {
            return innerClosed;
        }
    }

    @Test
    public void testNormalIterationClosesAndThenRejectsWithStacklessFastException() {
        final FailingIterator iterator = new FailingIterator(false, false);
        Assertions.assertThat(iterator.hasNext()).isTrue();
        Assertions.assertThat(iterator.next()).isEqualTo(42);
        Assertions.assertThat(iterator.hasNext()).isFalse();
        Assertions.assertThat(iterator.isClosed()).isTrue();
        Assertions.assertThat(iterator.isInnerClosed()).isTrue();

        final FastNoSuchElementException caught = catchFast(iterator);
        Assertions.assertThat(caught).isNotNull();
        Assertions.assertThat(caught.getStackTrace().length).isEqualTo(0);
    }

    @Test
    public void testPlainNoSuchElementIsConvertedAndClosed() {
        final FailingIterator iterator = new FailingIterator(false, true);
        final FastNoSuchElementException caught = catchFast(iterator);
        Assertions.assertThat(caught).isNotNull();
        Assertions.assertThat(caught.getStackTrace().length).isEqualTo(0);
        Assertions.assertThat(iterator.isClosed()).isTrue();
        Assertions.assertThat(iterator.isInnerClosed()).isTrue();
    }

    @Test
    public void testNullNextThrowsAndCloses() {
        final FailingIterator iterator = new FailingIterator(true, false);
        Assertions.assertThatThrownBy(() -> iterator.next()).isInstanceOf(NullPointerException.class);
        Assertions.assertThat(iterator.isClosed()).isTrue();
        Assertions.assertThat(iterator.isInnerClosed()).isTrue();
    }

    @Test
    public void testGenericIdentityConversionPassesThroughNonNullAndNull() {
        final IGenericIterator<Integer> iterator = new FailingIterator(false, false);
        Assertions.assertThat(IGenericIterator.valueOfValues(iterator)).isSameAs(iterator);
        final IGenericIterable<Integer> iterable = () -> iterator;
        Assertions.assertThat(IGenericIterable.valueOfValues(iterable)).isSameAs(iterable);

        final IGenericIterator<IGenericHistoricalEntry<Object>> nullIterator = null;
        final IGenericIterable<IGenericHistoricalEntry<Object>> nullEntries = null;
        Assertions.assertThat(IGenericIterator.valueOf(nullIterator)).isNull();
        Assertions.assertThat(IGenericIterable.valueOf(nullEntries)).isNull();
    }

    private static FastNoSuchElementException catchFast(final IGenericIterator<Integer> iterator) {
        try {
            iterator.next();
            return null;
        } catch (final FastNoSuchElementException e) {
            return e;
        }
    }

}
