package de.invesdwin.util.collections.array.primitive.bitset;

import java.util.BitSet;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;

/**
 * {@code LongArrayPrimitiveBitSetBase} is a port of {@code java.util.BitSet} over an {@code ILongPrimitiveArray}.
 * Its {@code and()} looped to {@code words.size()} while every sibling operation - {@code or}, {@code xor},
 * {@code andNot}, {@code intersects} - clamps to {@code Integers.min(words.size(), set.words.size())}. And
 * {@code words.size()} is a capacity-backed length that the tail zeroing above the loop never shrinks, so AND-ing with
 * a NARROWER set read past the end of that set's word array: {@code ArrayIndexOutOfBoundsException}. The other width
 * order was fine, which is why a fixed-width caller never saw it.
 * <p>
 * Offline cells: pure data structures, and {@code java.util.BitSet} is the oracle the port is supposed to match.
 */
@NotThreadSafe
public class LongArrayPrimitiveBitSetAndWidthTest {

    private static final int WORD_BITS = 64;

    @Test
    public void andWithANarrowerSetDoesNotReadPastItsEnd() {
        final LongArrayPrimitiveBitSetBase wider = new LongArrayPrimitiveBitSetBase(WORD_BITS * 3);
        wider.set(0);
        wider.set(64);
        wider.set(128);
        wider.set(190);
        final LongArrayPrimitiveBitSetBase narrower = new LongArrayPrimitiveBitSetBase(WORD_BITS);
        narrower.set(0);
        narrower.set(63);

        wider.and(narrower);

        Assertions.assertThat(wider.get(0)).as("the common word still intersects").isTrue();
        Assertions.assertThat(wider.get(64)).as("everything past the narrower set's width is cleared").isFalse();
        Assertions.assertThat(wider.get(128)).isFalse();
        Assertions.assertThat(wider.get(190)).isFalse();
        Assertions.assertThat(wider.cardinality()).isEqualTo(1);
    }

    @Test
    public void andAgreesWithTheJdkBitSetForEveryWidthPair() {
        for (int widerWords = 1; widerWords <= 5; widerWords++) {
            for (int otherWords = 1; otherWords <= 5; otherWords++) {
                final LongArrayPrimitiveBitSetBase house = newHouse(widerWords, 7);
                final LongArrayPrimitiveBitSetBase houseOther = newHouse(otherWords, 5);
                final BitSet jdk = newJdk(widerWords, 7);
                final BitSet jdkOther = newJdk(otherWords, 5);

                house.and(houseOther);
                jdk.and(jdkOther);

                Assertions.assertThat(house.cardinality()).as("cardinality " + widerWords + " and " + otherWords)
                        .isEqualTo(jdk.cardinality());
                for (int i = 0; i < widerWords * WORD_BITS; i++) {
                    Assertions.assertThat(house.get(i)).as("bit " + i + " of " + widerWords + " and " + otherWords)
                            .isEqualTo(jdk.get(i));
                }
            }
        }
    }

    @Test
    public void andZeroesTheTailBeyondTheNarrowerSetJustLikeTheJdk() {
        final LongArrayPrimitiveBitSetBase wider = newHouse(4, 3);
        final LongArrayPrimitiveBitSetBase narrower = newHouse(1, 5);
        wider.and(narrower);
        for (int i = WORD_BITS; i < 4 * WORD_BITS; i++) {
            Assertions.assertThat(wider.get(i)).as("tail bit " + i + " must be cleared by the AND").isFalse();
        }
    }

    @Test
    public void orRangeWithANarrowerArgumentDoesNotReadPastTheArgument() {
        //the reachable sibling of the (unreachable) or()/xor() tail copies: the copy used a length taken from THIS
        //set's size and passed the argument as both source and destination, so a wider this set with a range ending
        //inside its own extra words read the argument past its end
        //four words against one, with the range ending at a word boundary inside this set: the copy's guard holds
        //(1 < 2) and the old length expression then asked for words[1] and words[2] of a ONE-word argument
        final LongArrayPrimitiveBitSetBase wider = new LongArrayPrimitiveBitSetBase(WORD_BITS * 4);
        final LongArrayPrimitiveBitSetBase narrower = new LongArrayPrimitiveBitSetBase(WORD_BITS);
        wider.set(150);
        narrower.set(10);

        wider.orRange(narrower, 0, 2 * WORD_BITS);

        Assertions.assertThat(wider.get(150)).as("the argument has nothing in that word, so this set keeps its bit")
                .isTrue();
        Assertions.assertThat(wider.get(10)).as("the common words still or in").isTrue();
    }

    @Test
    public void theSiblingOperationsAlreadyClampAndAlsoMatchTheJdk() {
        // why and() is the odd one out rather than the whole class: the neighbours already use the min bound, and they
        // match the JDK across the same width pairs - pinned so a future edit can not quietly regress them either.
        for (int aWords = 1; aWords <= 4; aWords++) {
            for (int bWords = 1; bWords <= 4; bWords++) {
                final LongArrayPrimitiveBitSetBase a = newHouse(aWords, 11);
                final LongArrayPrimitiveBitSetBase b = newHouse(bWords, 13);
                final BitSet jdkA = newJdk(aWords, 11);
                final BitSet jdkB = newJdk(bWords, 13);

                Assertions.assertThat(a.intersects(b)).as("intersects " + aWords + "/" + bWords)
                        .isEqualTo(jdkA.intersects(jdkB));

                a.andNot(b);
                jdkA.andNot(jdkB);
                Assertions.assertThat(a.cardinality()).as("andNot cardinality " + aWords + "/" + bWords)
                        .isEqualTo(jdkA.cardinality());
                for (int i = 0; i < aWords * WORD_BITS; i++) {
                    Assertions.assertThat(a.get(i)).as("andNot bit " + i).isEqualTo(jdkA.get(i));
                }
            }
        }
    }

    private static LongArrayPrimitiveBitSetBase newHouse(final int words, final int stride) {
        final LongArrayPrimitiveBitSetBase set = new LongArrayPrimitiveBitSetBase(words * WORD_BITS);
        for (int i = 0; i < words * WORD_BITS; i++) {
            if (i % stride == 0) {
                set.set(i);
            }
        }
        return set;
    }

    private static BitSet newJdk(final int words, final int stride) {
        final BitSet set = new BitSet(words * WORD_BITS);
        for (int i = 0; i < words * WORD_BITS; i++) {
            if (i % stride == 0) {
                set.set(i);
            }
        }
        return set;
    }

}
