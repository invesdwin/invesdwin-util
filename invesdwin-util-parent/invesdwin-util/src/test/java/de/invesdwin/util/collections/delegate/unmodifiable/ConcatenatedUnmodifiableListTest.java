package de.invesdwin.util.collections.delegate.unmodifiable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.Arrays;
import de.invesdwin.util.collections.iterable.collection.ListIteratorCloseableIterator;
import de.invesdwin.util.collections.iterable.collection.RandomAccessListCloseableIterator;

/**
 * Pins the equals/hashCode contract of ConcatenatedUnmodifiableList: equals is JDK List content
 * equality (partition-insensitive), so per the JDK List contract the hash must be the content
 * sequence hash — [1,2]+[] must equal AND hash-equal [1]+[2] and any JDK list with that content.
 */
@NotThreadSafe
public class ConcatenatedUnmodifiableListTest {

    @Test
    public void testPartitionInsensitiveEqualPairsAgreeOnHash() {
        final ConcatenatedUnmodifiableList<Integer> a = new ConcatenatedUnmodifiableList<>(Arrays.asList(1, 2),
                Arrays.<Integer>asList());
        final ConcatenatedUnmodifiableList<Integer> b = new ConcatenatedUnmodifiableList<>(Arrays.asList(1),
                Arrays.asList(2));
        Assertions.assertThat(a.equals(b)).isTrue();
        Assertions.assertThat(b.equals(a)).isTrue();
        Assertions.assertThat(a.hashCode()).isEqualTo(b.hashCode());
    }

    @Test
    public void testJdkListContractAgreement() {
        final ConcatenatedUnmodifiableList<Integer> a = new ConcatenatedUnmodifiableList<>(Arrays.asList(1),
                Arrays.asList(2));
        final List<Integer> jdkList = Arrays.asList(1, 2);
        Assertions.assertThat(a.equals(jdkList)).isTrue();
        Assertions.assertThat(a.hashCode()).isEqualTo(jdkList.hashCode());
    }

    @Test
    public void testEmptyPairsAgreeOnHash() {
        final ConcatenatedUnmodifiableList<Integer> a = new ConcatenatedUnmodifiableList<>(Arrays.<Integer>asList(),
                Arrays.<Integer>asList());
        Assertions.assertThat(a.equals(Arrays.<Integer>asList())).isTrue();
        Assertions.assertThat(a.hashCode()).isEqualTo(Arrays.<Integer>asList().hashCode());
    }

    @Test
    public void testDifferentContentIsUnequal() {
        final ConcatenatedUnmodifiableList<Integer> a = new ConcatenatedUnmodifiableList<>(Arrays.asList(1, 2),
                Arrays.<Integer>asList());
        final ConcatenatedUnmodifiableList<Integer> b = new ConcatenatedUnmodifiableList<>(Arrays.asList(1, 3),
                Arrays.<Integer>asList());
        Assertions.assertThat(a.equals(b)).isFalse();
        Assertions.assertThat(b.equals(a)).isFalse();
    }


    @Test
    public void testIteratorTraversesLinkedChildrenSequentially() {
        final LinkedList<Integer> first = new LinkedList<Integer>() {
            @Override
            public Integer get(final int index) {
                throw new AssertionError("indexed get must not be used for linked children");
            }
        };
        first.add(1);
        first.add(2);
        final LinkedList<Integer> second = new LinkedList<Integer>() {
            @Override
            public Integer get(final int index) {
                throw new AssertionError("indexed get must not be used for linked children");
            }
        };
        second.add(3);
        final ConcatenatedUnmodifiableList<Integer> list = new ConcatenatedUnmodifiableList<Integer>(first, second);
        final Iterator<Integer> iterator = list.iterator();
        Assertions.assertThat(iterator).isInstanceOf(ListIteratorCloseableIterator.class);
        final List<Integer> iterated = new ArrayList<Integer>();
        while (iterator.hasNext()) {
            iterated.add(iterator.next());
        }
        Assertions.assertThat(iterated).isEqualTo(Arrays.asList(1, 2, 3));
        Assertions.assertThat(iterator.hasNext()).isFalse();
    }

    @Test
    public void testIteratorSelectsIndexVariantOnlyWhenBothChildrenAreRandomAccess() {
        final List<Integer> first = new ArrayList<Integer>(Arrays.asList(1, 2));
        final List<Integer> second = new ArrayList<Integer>(Arrays.asList(3, 4));
        final ConcatenatedUnmodifiableList<Integer> randomAccessList = new ConcatenatedUnmodifiableList<Integer>(first,
                second);
        final Iterator<Integer> indexedIterator = randomAccessList.iterator();
        Assertions.assertThat(indexedIterator).isInstanceOf(RandomAccessListCloseableIterator.class);
        final List<Integer> indexedValues = new ArrayList<Integer>();
        while (indexedIterator.hasNext()) {
            indexedValues.add(indexedIterator.next());
        }
        Assertions.assertThat(indexedValues).isEqualTo(Arrays.asList(1, 2, 3, 4));

        final List<Integer> linked = new LinkedList<Integer>() {
            @Override
            public Integer get(final int index) {
                throw new AssertionError("indexed get must not be used for linked children");
            }
        };
        linked.add(5);
        linked.add(6);
        final ConcatenatedUnmodifiableList<Integer> mixedList = new ConcatenatedUnmodifiableList<Integer>(first,
                linked);
        final Iterator<Integer> sequentialIterator = mixedList.iterator();
        Assertions.assertThat(sequentialIterator).isInstanceOf(ListIteratorCloseableIterator.class);
        final List<Integer> sequentialValues = new ArrayList<Integer>();
        while (sequentialIterator.hasNext()) {
            sequentialValues.add(sequentialIterator.next());
        }
        Assertions.assertThat(sequentialValues).isEqualTo(Arrays.asList(1, 2, 5, 6));
    }

}
