package de.invesdwin.util.collections.iterable;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.array.large.IBooleanLargeArray;
import de.invesdwin.util.collections.array.large.IDoubleLargeArray;
import de.invesdwin.util.collections.array.large.IIntegerLargeArray;
import de.invesdwin.util.collections.array.large.bitset.ILargeBitSet;
import de.invesdwin.util.error.FastNoSuchElementException;
import de.invesdwin.util.lang.Objects;

@NotThreadSafe
public class TypedIterableToArrayTest {

    private static final double[] DOUBLE_VALUES = { 1.5d, -2.5d, 3.25d };
    private static final int[] INTEGER_VALUES = { 7, -3, 11 };
    private static final boolean[] BOOLEAN_VALUES = { true, false, true };

    @Test
    public void doubleDrainPreservesSliceNullAndThrowContracts() {
        final IDoubleIterable iterable = doubleIterable(DOUBLE_VALUES);
        final IDoubleLargeArray sliced = iterable.toArray(5L);
        Assertions.assertThat(Objects.equals(new double[] { 1.5d, -2.5d, 3.25d }, sliced.asArrayCopy())).isTrue();
        final IDoubleLargeArray exact = iterable.toArrayThrow(3L);
        Assertions.assertThat(Objects.equals(DOUBLE_VALUES, exact.asArrayCopy())).isTrue();
        Assertions.assertThat(iterable.toArrayNull(3L)).isNotNull();
        Assertions.assertThat(iterable.toArrayNull(5L)).isNull();
        Assertions.assertThatThrownBy(() -> iterable.toArrayThrow(5L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("expected same amount of values: count=3 expected=5");
        Assertions.assertThatThrownBy(() -> iterable.toArrayThrow(2L))
                .isInstanceOf(IndexOutOfBoundsException.class);
    }

    @Test
    public void integerDrainPreservesSliceNullAndThrowContracts() {
        final IIntegerIterable iterable = integerIterable(INTEGER_VALUES);
        final IIntegerLargeArray sliced = iterable.toArray(5L);
        Assertions.assertThat(Objects.equals(new int[] { 7, -3, 11 }, sliced.asArrayCopy())).isTrue();
        final IIntegerLargeArray exact = iterable.toArrayThrow(3L);
        Assertions.assertThat(Objects.equals(INTEGER_VALUES, exact.asArrayCopy())).isTrue();
        Assertions.assertThat(iterable.toArrayNull(3L)).isNotNull();
        Assertions.assertThat(iterable.toArrayNull(5L)).isNull();
        Assertions.assertThatThrownBy(() -> iterable.toArrayThrow(5L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("expected same amount of values: count=3 expected=5");
        Assertions.assertThatThrownBy(() -> iterable.toArrayThrow(2L))
                .isInstanceOf(IndexOutOfBoundsException.class);
    }

    @Test
    public void booleanDrainAndDeprecatedArrayPreserveBooleanValues() {
        final IBooleanIterable iterable = booleanIterable(BOOLEAN_VALUES);
        final IBooleanLargeArray sliced = iterable.toArray(5L);
        Assertions.assertThat(Objects.equals(new boolean[] { true, false, true }, sliced.asArrayCopy())).isTrue();
        final IBooleanLargeArray exact = iterable.toArrayThrow(3L);
        Assertions.assertThat(Objects.equals(BOOLEAN_VALUES, exact.asArrayCopy())).isTrue();
        Assertions.assertThat(iterable.toArrayNull(3L)).isNotNull();
        Assertions.assertThat(iterable.toArrayNull(5L)).isNull();
        final IBooleanLargeArray deprecated = iterable.toArray();
        Assertions.assertThat(Objects.equals(BOOLEAN_VALUES, deprecated.asArrayCopy())).isTrue();
        Assertions.assertThatThrownBy(() -> iterable.toArrayThrow(5L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("expected same amount of values: count=3 expected=5");
        Assertions.assertThatThrownBy(() -> iterable.toArrayThrow(2L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("expected same amount of values: count=3 expected=2");
    }

    @Test
    public void booleanBitsetDrainsPreserveTrueIndicesAndBounds() {
        final IBooleanIterable iterable = booleanIterable(BOOLEAN_VALUES);
        final ILargeBitSet bitSet = iterable.toBitSet(4L);
        Assertions.assertThat(bitSet.size()).isEqualTo(4);
        Assertions.assertThat(bitSet.contains(0L)).isTrue();
        Assertions.assertThat(bitSet.contains(1L)).isFalse();
        Assertions.assertThat(bitSet.contains(2L)).isTrue();
        Assertions.assertThat(iterable.toBitSetNull(3L)).isNotNull();
        Assertions.assertThat(iterable.toBitSetNull(4L)).isNull();
        final ILargeBitSet exact = iterable.toBitSetThrow(3L);
        Assertions.assertThat(exact.size()).isEqualTo(3);
        Assertions.assertThat(exact.contains(0L)).isTrue();
        Assertions.assertThat(exact.contains(1L)).isFalse();
        Assertions.assertThat(exact.contains(2L)).isTrue();
        Assertions.assertThatThrownBy(() -> iterable.toBitSetThrow(4L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("expected same amount of values: count=3 expected=4");
    }

    private static IDoubleIterable doubleIterable(final double[] values) {
        return () -> new IDoubleIterator() {
            private int index;

            @Override
            public boolean hasNext() {
                return index < values.length;
            }

            @Override
            public double next() {
                if (index >= values.length) {
                    throw FastNoSuchElementException.getInstance("end reached");
                }
                return values[index++];
            }

            @Override
            public void close() {
                //noop
            }
        };
    }

    private static IIntegerIterable integerIterable(final int[] values) {
        return () -> new IIntegerIterator() {
            private int index;

            @Override
            public boolean hasNext() {
                return index < values.length;
            }

            @Override
            public int next() {
                if (index >= values.length) {
                    throw FastNoSuchElementException.getInstance("end reached");
                }
                return values[index++];
            }

            @Override
            public void close() {
                //noop
            }
        };
    }

    private static IBooleanIterable booleanIterable(final boolean[] values) {
        return () -> new IBooleanIterator() {
            private int index;

            @Override
            public boolean hasNext() {
                return index < values.length;
            }

            @Override
            public boolean next() {
                if (index >= values.length) {
                    throw FastNoSuchElementException.getInstance("end reached");
                }
                return values[index++];
            }

            @Override
            public void close() {
                //noop
            }
        };
    }

}
