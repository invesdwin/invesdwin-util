package de.invesdwin.util.collections.array.large.bitset;

import java.util.BitSet;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.array.large.heap.HeapLongLargeArray;
import de.invesdwin.util.error.FastIndexOutOfBoundsException;

/**
 * The large (fixed-size backing array) sibling of {@link LongArrayLargeBitSetBase}'s primitive counterpart, checked
 * for the same port omission: {@code and()} zeroed the tail beyond {@code set.words.size()} and then looped
 * {@code i < words.size()}, reading {@code set.words.get(i)} — past the end of the NARROWER set's word array
 * ({@code HeapLongLargeArray.get} is a bare {@code values[index]}, {@code BufferLongLargeArray.get} bounds-checks and
 * throws). Its siblings ({@code or}, {@code xor}, {@code andNot}, {@code intersects}) all clamp with
 * {@code Longs.min(...)}, which is what makes {@code and()} the odd one out.
 * <p>
 * These backing arrays never grow — {@code ensureCapacity} throws by design — so the fixed-size contract is pinned
 * here as well: an operation whose argument is WIDER than this set is refused, while a narrower argument is handled
 * within the common words.
 * <p>
 * Offline cells: plain arrays of longs, with {@code java.util.BitSet} as the oracle the port mirrors.
 */
@NotThreadSafe
public class LongArrayLargeBitSetAndWidthTest {

    private static final int BITS_PER_WORD = 64;

    private static LongArrayLargeBitSetBase newBase(final int words) {
        return new LongArrayLargeBitSetBase(new HeapLongLargeArray(new long[words]),
                (long) words * BITS_PER_WORD);
    }

    private static void populate(final LongArrayLargeBitSetBase base, final int words, final int stride) {
        for (int i = 0; i < words * BITS_PER_WORD; i++) {
            if (i % stride == 0) {
                base.set(i);
            }
        }
    }

    private static BitSet jdk(final int words, final int stride) {
        final BitSet set = new BitSet(words * BITS_PER_WORD);
        for (int i = 0; i < words * BITS_PER_WORD; i++) {
            if (i % stride == 0) {
                set.set(i);
            }
        }
        return set;
    }

    @Test
    public void andWithANarrowerSetDoesNotReadPastItsEnd() {
        final LongArrayLargeBitSetBase wider = newBase(4);
        wider.set(0);
        wider.set(64);
        wider.set(128);
        wider.set(192);
        final LongArrayLargeBitSetBase narrower = newBase(2);
        narrower.set(0);
        narrower.set(100);

        wider.and(narrower);

        Assertions.assertThat(wider.get(0)).as("the common words still intersect").isTrue();
        Assertions.assertThat(wider.get(100)).as("nothing outside the narrower set's own bits appears").isFalse();
        Assertions.assertThat(wider.get(64)).as("words beyond the narrower set are cleared").isFalse();
        Assertions.assertThat(wider.get(128)).isFalse();
        Assertions.assertThat(wider.get(192)).isFalse();
    }

    @Test
    public void andAgreesWithTheJdkBitSetForEveryWidthPair() {
        for (int thisWords = 1; thisWords <= 4; thisWords++) {
            for (int otherWords = 1; otherWords <= 4; otherWords++) {
                final LongArrayLargeBitSetBase house = newBase(thisWords);
                final LongArrayLargeBitSetBase houseOther = newBase(otherWords);
                populate(house, thisWords, 7);
                populate(houseOther, otherWords, 5);
                final BitSet jdk = jdk(thisWords, 7);
                final BitSet jdkOther = jdk(otherWords, 5);

                house.and(houseOther);
                jdk.and(jdkOther);

                for (int i = 0; i < thisWords * BITS_PER_WORD; i++) {
                    Assertions.assertThat(house.get(i))
                            .as("bit " + i + " of " + thisWords + " and " + otherWords + " words")
                            .isEqualTo(jdk.get(i));
                }
            }
        }
    }

    @Test
    public void theSiblingWordWiseOperationsAlreadyMatchTheJdkAcrossWidths() {
        for (int thisWords = 1; thisWords <= 4; thisWords++) {
            for (int otherWords = 1; otherWords <= 4; otherWords++) {
                final LongArrayLargeBitSetBase a = newBase(thisWords);
                final LongArrayLargeBitSetBase b = newBase(otherWords);
                populate(a, thisWords, 11);
                populate(b, otherWords, 13);
                final BitSet jdkA = jdk(thisWords, 11);
                final BitSet jdkB = jdk(otherWords, 13);

                Assertions.assertThat(a.intersects(b)).as("intersects " + thisWords + "/" + otherWords)
                        .isEqualTo(jdkA.intersects(jdkB));

                a.andNot(b);
                jdkA.andNot(jdkB);
                for (int i = 0; i < thisWords * BITS_PER_WORD; i++) {
                    Assertions.assertThat(a.get(i)).as("andNot bit " + i + " of " + thisWords + "/" + otherWords)
                            .isEqualTo(jdkA.get(i));
                }
            }
        }
    }

    @Test
    public void orKeepsTheWiderSetsOwnTailAndRefusesANarrowerBacking() {
        //the backing array never grows (ensureCapacity throws), so an argument wider than this set is refused by design,
        //while a narrower one must leave this set's extra words untouched - the JDK's tail copy would be empty here
        final LongArrayLargeBitSetBase wider = newBase(3);
        final LongArrayLargeBitSetBase widerOther = newBase(1);
        wider.set(128); //only in the third word
        populate(wider, 3, 7);
        populate(widerOther, 1, 5);
        final BitSet jdkWider = jdk(3, 7);
        jdkWider.set(128);
        final BitSet jdkNarrower = jdk(1, 5);

        wider.or(widerOther);
        jdkWider.or(jdkNarrower);
        for (int i = 0; i < 3 * BITS_PER_WORD; i++) {
            Assertions.assertThat(wider.get(i)).as("or bit " + i).isEqualTo(jdkWider.get(i));
        }

        final LongArrayLargeBitSetBase narrow = newBase(1);
        final LongArrayLargeBitSetBase broad = newBase(3);
        narrow.set(0);
        broad.set(128);
        Assertions.assertThatThrownBy(() -> narrow.or(broad))
                .as("this backing array cannot grow to the argument's width")
                .isInstanceOf(FastIndexOutOfBoundsException.class);
    }

}
