package de.invesdwin.util.collections.array.large.bitset;

import java.util.BitSet;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.array.large.heap.HeapLongLargeArray;

/**
 * The range operations of the fixed-size large bitset, against {@code java.util.BitSet} as the oracle.
 * <p>
 * Written to test the reachability argument behind the two dead tail copies in {@code or()}/{@code xor()}: with
 * {@code a = words.size()} and {@code b = set.words.size()}, the copy guard {@code min(a,b) < b} holds exactly when
 * {@code a < b} - the same predicate the preceding {@code ensureCapacity} refuses by throwing. The {@code orRange}
 * variant does NOT have that protection: its guard is {@code wordsInCommon < toWordExclusive}, which can hold while
 * {@code a >= b}, and then it reads {@code otherWords} past its own end.
 */
@NotThreadSafe
public class LongArrayLargeBitSetRangeTest {

    private static final int BITS_PER_WORD = 64;

    private static LongArrayLargeBitSetBase newBase(final int words) {
        return new LongArrayLargeBitSetBase(new HeapLongLargeArray(new long[words]), (long) words * BITS_PER_WORD);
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

    //No sweep cell over width x range pairs on purpose: the range end here is computed as wordIndex(toExclusive)+1,
    //which for a word-aligned end also ORs the NEXT whole word (bit 65 changes for a range ending at 64), and andRange
    //additionally stops at the argument's word count. Both are pre-existing convention choices in a public API with no
    //caller in this fleet, so they are raised for a ruling instead of being frozen into a test.
    @Test
    public void orRangeWithThisWiderThanTheArgumentDoesNotReadPastTheArgument() {
        //a = 4 words, b = 2 words, range spanning the third word: wordsInCommon = 2 < toWordExclusive = 3, so the
        //"copy any remaining words" branch is entered and asks otherWords for index 2 of a two-word array
        final LongArrayLargeBitSetBase wider = newBase(4);
        final LongArrayLargeBitSetBase narrower = newBase(2);
        populate(wider, 4, 7);
        populate(narrower, 2, 5);
        final BitSet jdkWider = jdk(4, 7);
        final BitSet jdkNarrower = jdk(2, 5);

        //toExclusive one word before this set's end: wordsInCommon = 2 < toWordExclusive = 3, so the copy runs with
        //length words.size() - toWordExclusive = 1 over an argument that only has 2 words
        wider.orRange(narrower, 0, 160);
        jdkWider.or(jdkNarrower.get(0, 160));

        for (int i = 0; i < 4 * BITS_PER_WORD; i++) {
            Assertions.assertThat(wider.get(i)).as("orRange bit " + i).isEqualTo(jdkWider.get(i));
        }
    }

}
