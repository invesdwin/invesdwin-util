package de.invesdwin.util.collections.iterable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.Arrays;
import de.invesdwin.util.error.FastNoSuchElementException;

@NotThreadSafe
public class FlatteningIteratorTest {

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
    public void testFlattensInOrderAndEndsStacklessly() {
        final Iterator<String> first = Arrays.asList("a", "b").iterator();
        final Iterator<String> empty = new ArrayList<String>().iterator();
        final Iterator<String> last = Arrays.asList("c").iterator();
        final FlatteningIterator<String> iterator = new FlatteningIterator<String>(first, empty, last);
        Assertions.assertThat(collect(iterator)).isEqualTo(Arrays.asList("a", "b", "c"));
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
    public void testChildNoSuchElementExceptionIsNotSwallowedAsEndOfData() {
        final ICloseableIterator<String> broken = new ICloseableIterator<String>() {
            @Override
            public boolean hasNext() {
                return true;
            }

            @Override
            public String next() {
                //CHECKSTYLE:OFF - this cell deliberately supplies the stack-filling JDK exception to pin conversion
                throw new NoSuchElementException("broken child");
                //CHECKSTYLE:ON
            }

            @Override
            public void close() {}

            @Override
            public void remove() {
                throw new UnsupportedOperationException();
            }
        };
        final FlatteningIterator<String> iterator = new FlatteningIterator<String>(broken);
        Assertions.assertThatThrownBy(() -> iterator.next()).isInstanceOf(NoSuchElementException.class)
                .hasMessage("broken child");
    }

}
