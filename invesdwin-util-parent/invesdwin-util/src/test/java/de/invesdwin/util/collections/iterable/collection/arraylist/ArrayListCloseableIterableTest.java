package de.invesdwin.util.collections.iterable.collection.arraylist;

import java.util.ArrayList;
import de.invesdwin.util.collections.Arrays;
import java.util.List;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.iterable.ICloseableIterator;

@NotThreadSafe
public class ArrayListCloseableIterableTest {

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
    public void testSnapshotBackingArrayWhileListGrows() {
        final ArrayList<Integer> list = new ArrayList<Integer>(4);
        for (int i = 0; i < 4; i++) {
            list.add(i);
        }
        final ArrayListCloseableIterable<Integer> iterable = new ArrayListCloseableIterable<Integer>(list);
        final ICloseableIterator<Integer> snapshot = iterable.iterator();
        list.add(4);
        list.set(0, 99);
        Assertions.assertThat(collect(snapshot)).isEqualTo(Arrays.asList(0, 1, 2, 3));
        Assertions.assertThat(collect(iterable.iterator())).isEqualTo(Arrays.asList(99, 1, 2, 3, 4));
    }

    @Test
    public void testResetRefreshesAfterSizePreservingTrimToSize() {
        final ArrayList<Integer> list = new ArrayList<Integer>(20);
        for (int i = 0; i < 7; i++) {
            list.add(i);
        }
        final ArrayListCloseableIterable<Integer> iterable = new ArrayListCloseableIterable<Integer>(list);
        Assertions.assertThat(collect(iterable.iterator())).isEqualTo(Arrays.asList(0, 1, 2, 3, 4, 5, 6));
        list.trimToSize();
        list.set(5, 99);
        iterable.reset();
        Assertions.assertThat(collect(iterable.iterator())).isEqualTo(Arrays.asList(0, 1, 2, 3, 4, 99, 6));
        Assertions.assertThat(collect(iterable.reverseIterator())).isEqualTo(Arrays.asList(6, 99, 4, 3, 2, 1, 0));
    }

    @Test
    public void testRangedIteratorsAndReset() {
        final ArrayList<Integer> list = new ArrayList<Integer>(Arrays.asList(0, 1, 2, 3, 4, 5, 6));
        final ArrayListCloseableIterable<Integer> iterable = new ArrayListCloseableIterable<Integer>(list);
        Assertions.assertThat(collect(iterable.iterator(1, 4))).isEqualTo(Arrays.asList(1, 2, 3, 4));
        Assertions.assertThat(collect(iterable.reverseIterator(4, 1))).isEqualTo(Arrays.asList(4, 3, 2, 1));
        iterable.reset();
        Assertions.assertThat(collect(iterable.iterator())).isEqualTo(Arrays.asList(0, 1, 2, 3, 4, 5, 6));
    }

}
