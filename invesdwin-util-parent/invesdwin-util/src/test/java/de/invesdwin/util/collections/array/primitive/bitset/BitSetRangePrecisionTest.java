package de.invesdwin.util.collections.array.primitive.bitset;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.array.large.bitset.LongArrayLargeBitSetBase;
import de.invesdwin.util.collections.array.large.heap.HeapLongLargeArray;
import de.invesdwin.util.error.FastIndexOutOfBoundsException;
import de.invesdwin.util.math.Integers;

/**
 * Bit-precise range semantics for the two hand-rolled bitset ports:
 * {@code LongArrayPrimitiveBitSetBase} and {@code LongArrayLargeBitSetBase}.
 * <p>
 * Ruled 2026-12-04 by Edwin ("Make bit-precise"): the range operations must obey
 * {@code op(i) = a[i] OP b[i]} for {@code i} inside {@code [fromInclusive, toExclusive)} and {@code a[i]} unchanged
 * outside it, with the argument implicitly zero past its own words. The port had instead been word-granular - the
 * end was {@code wordIndex(toExclusive)+1}, so a word-aligned end also covered the NEXT whole word, a mid-word end
 * touched the remainder of its word, and {@code andRange} additionally stopped at the argument's word count, leaving
 * bits set where the argument was implicitly zero.
 * <p>
 * The oracle here is the definition itself (a boolean reference), not {@code java.util.BitSet}: the JDK has no
 * range-and/range-or to compare against. Offsets deliberately straddle word boundaries, since that is where the
 * difference lives.
 */
@NotThreadSafe
public class BitSetRangePrecisionTest {

    private static final int WORD_BITS = 64;

    // ---------------------------------------------------------------- primitives

    @Test
    public void primitiveAndRangeIsBitPrecise() {
        for (int aWords = 1; aWords <= 4; aWords++) {
            for (int bWords = 0; bWords <= 4; bWords++) {
                for (int[] range : ranges(aWords)) {
                    checkPrimitive(aWords, bWords, range[0], range[1], true);
                }
            }
        }
    }

    @Test
    public void primitiveOrRangeIsBitPrecise() {
        for (int aWords = 1; aWords <= 4; aWords++) {
            for (int bWords = 1; bWords <= aWords; bWords++) {
                for (int[] range : ranges(aWords)) {
                    checkPrimitive(aWords, bWords, range[0], range[1], false);
                }
            }
        }
    }

    @Test
    public void primitiveOrRangeRefusesAnArgumentWiderThanThisSet() {
        final LongArrayPrimitiveBitSetBase narrow = new LongArrayPrimitiveBitSetBase(WORD_BITS);
        final LongArrayPrimitiveBitSetBase broad = new LongArrayPrimitiveBitSetBase(WORD_BITS * 3);
        narrow.set(0);
        broad.set(128);
        Assertions.assertThatThrownBy(() -> narrow.orRange(broad, 0, WORD_BITS))
                .as("the fixed-size design refuses rather than dropping the argument's extra bits quietly")
                .isInstanceOf(FastIndexOutOfBoundsException.class);
    }

    private void checkPrimitive(final int aWords, final int bWords, final int from, final int toExclusive,
            final boolean and) {
        final int aBits = aWords * WORD_BITS;
        final LongArrayPrimitiveBitSetBase a = new LongArrayPrimitiveBitSetBase(aBits);
        final LongArrayPrimitiveBitSetBase b = new LongArrayPrimitiveBitSetBase(Integers.max(1, bWords) * WORD_BITS);
        final boolean[] aRef = new boolean[aBits];
        final boolean[] bRef = new boolean[bWords * WORD_BITS];
        for (int i = 3; i < aBits; i += 3) {
            a.set(i);
            aRef[i] = true;
        }
        for (int i = 5; i < bWords * WORD_BITS; i += 5) {
            b.set(i);
            bRef[i] = true;
        }

        if (and) {
            a.andRange(b, from, toExclusive);
        } else {
            a.orRange(b, from, toExclusive);
        }

        for (int i = 0; i < aBits; i++) {
            final boolean other = i < bRef.length && bRef[i];
            final boolean expected;
            if (i >= from && i < toExclusive) {
                expected = and ? (aRef[i] && other) : (aRef[i] || other);
            } else {
                expected = aRef[i];
            }
            Assertions.assertThat(a.get(i)).as("primitive " + (and ? "andRange" : "orRange") + " bit " + i + " of "
                    + aWords + "/" + bWords + " words, range [" + from + "," + toExclusive + ")").isEqualTo(expected);
        }
    }

    // ---------------------------------------------------------------- large

    @Test
    public void largeAndRangeIsBitPrecise() {
        for (int aWords = 1; aWords <= 4; aWords++) {
            for (int bWords = 0; bWords <= 4; bWords++) {
                for (int[] range : ranges(aWords)) {
                    checkLarge(aWords, bWords, range[0], range[1], true);
                }
            }
        }
    }

    @Test
    public void largeOrRangeIsBitPrecise() {
        for (int aWords = 1; aWords <= 4; aWords++) {
            for (int bWords = 1; bWords <= aWords; bWords++) {
                for (int[] range : ranges(aWords)) {
                    checkLarge(aWords, bWords, range[0], range[1], false);
                }
            }
        }
    }

    @Test
    public void largeOrRangeRefusesAnArgumentWiderThanThisSet() {
        final LongArrayLargeBitSetBase narrow = newLarge(1);
        final LongArrayLargeBitSetBase broad = newLarge(3);
        narrow.set(0);
        broad.set(128);
        Assertions.assertThatThrownBy(() -> narrow.orRange(broad, 0, WORD_BITS))
                .isInstanceOf(FastIndexOutOfBoundsException.class);
    }

    private void checkLarge(final int aWords, final int bWords, final int from, final int toExclusive,
            final boolean and) {
        final int aBits = aWords * WORD_BITS;
        final LongArrayLargeBitSetBase a = newLarge(aWords);
        final LongArrayLargeBitSetBase b = newLarge(Integers.max(1, bWords));
        final boolean[] aRef = new boolean[aBits];
        final boolean[] bRef = new boolean[bWords * WORD_BITS];
        for (int i = 3; i < aBits; i += 3) {
            a.set(i);
            aRef[i] = true;
        }
        for (int i = 5; i < bWords * WORD_BITS; i += 5) {
            b.set(i);
            bRef[i] = true;
        }

        if (and) {
            a.andRange(b, from, toExclusive);
        } else {
            a.orRange(b, from, toExclusive);
        }

        for (int i = 0; i < aBits; i++) {
            final boolean other = i < bRef.length && bRef[i];
            final boolean expected;
            if (i >= from && i < toExclusive) {
                expected = and ? (aRef[i] && other) : (aRef[i] || other);
            } else {
                expected = aRef[i];
            }
            Assertions.assertThat(a.get(i)).as("large " + (and ? "andRange" : "orRange") + " bit " + i + " of "
                    + aWords + "/" + bWords + " words, range [" + from + "," + toExclusive + ")").isEqualTo(expected);
        }
    }

    private static LongArrayLargeBitSetBase newLarge(final int words) {
        return new LongArrayLargeBitSetBase(new HeapLongLargeArray(new long[words]), (long) words * WORD_BITS);
    }

    /**
     * Range ends that separate a bit-precise implementation from a word-granular one: exactly on a word boundary,
     * one bit past it, one bit before it, mid-word pairs, a single bit, and an empty range.
     */
    private static int[][] ranges(final int words) {
        return new int[][] { { 0, 1 }, { 63, 64 }, { 64, 65 }, { 62, 66 }, { 0, WORD_BITS }, { WORD_BITS, WORD_BITS },
                { WORD_BITS - 1, WORD_BITS + 1 }, { 3, words * WORD_BITS - 3 }, { 0, words * WORD_BITS } };
    }

}
