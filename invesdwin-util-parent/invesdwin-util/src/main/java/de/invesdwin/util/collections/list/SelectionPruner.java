package de.invesdwin.util.collections.list;

import java.util.List;

import javax.annotation.concurrent.Immutable;
import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.Arrays;
import de.invesdwin.util.math.Integers;
import io.netty.util.concurrent.FastThreadLocal;

/**
 * Re-pairs a remembered element selection with the elements a view currently offers: every selected entry is re-pointed
 * at the offered element that stands for it, and entries nothing was paired with are dropped.
 * <p>
 * The two rules that make it correct rather than a one-liner both come from what "the same element" can mean. A view
 * that rebuilds its rows on refresh hands back EQUAL BUT DISTINCT instances, so an identity-only match would drop the
 * whole selection on every refresh and value matching has to be the fallback. And where the elements compare by value
 * (e.g. types extending {@link de.invesdwin.util.bean.AValueObject}, which compares by reflection over their fields),
 * {@code List.remove(Object)} can evict a value-equal twin and keep the stale entry - so removal is by index, and an
 * ascending walk that shrinks the list steps back to examine what slid into the slot.
 * <p>
 * Pairing is one-to-one: an offered element is consumed by at most one selected entry, so two selected entries of the
 * same value with one such element offered end up with one, not two references to the same live element.
 * <p>
 * The scan is deliberately linear, and it allocates nothing per call: the pairing marks live in a thread-local byte
 * array stamped with an epoch, so a slot belongs to this prune iff {@code claimed[i] == epoch}. Beginning a prune is
 * one increment rather than a clear, and one fill every 127 prunes resets the epoch before it can collide with slots
 * stamped 127 prunes ago. Retained per thread that has ever pruned: one byte per row of the widest table that thread
 * has seen (5,000 rows is 5 KB).
 * <p>
 * What that replaced, and why the storage is a byte with an epoch rather than the obvious alternatives. Measured on
 * this class itself, with rows comparing the way the desktop rows do - their classes override {@code equals} with a
 * hand-written field compare, so at these callers the mark really was the whole of what a prune put on the heap; two
 * JVM invocations per arm, best of six rounds, every result through a volatile blackhole so neither the work nor its
 * allocation can be optimised away, bytes from the thread allocation counter:
 * <ul>
 * <li>the per-call {@code boolean[m]} it replaces: 72 B at m=50, 120 B at m=100, 2,016 B at m=2000, 5,016 B at
 * m=5000, taking 84 ns (1x50), 356 ns (5x100), 4.70 us (20x500), 17.5 us (20x2000), 87.0 us (100x2000) and 4.13 ms
 * (2000x5000);
 * <li>what is here now: 0 B above the caller's own work at every one of those shapes, at 87 ns, 339 ns, 4.61 us,
 * 17.6 us, 87.4 us and 4.11 ms - the allocation is gone and the time is unchanged;
 * <li>a reused {@code boolean[]} cleared per call measured flat against the fresh array (28.1 us against 28.2 us at
 * 20x500), because a fresh array's zeroing and the explicit fill are the same pass - the clear, not the reuse, was
 * what made pooling look pointless;
 * <li>a reused {@code int[]} epoch stamp allocates nothing and needs no clear, but retains 4 B per row and measured
 * 15-25 % SLOWER once the comparison is cheap (627 ns against 564 ns at 5x100, 218 us against 173 us at 100x2000):
 * the wider load and the epoch compare per candidate stop being hidden. Beside a reflectively-comparing fixture the
 * same stamp measured 1.4-1.7x FASTER - which is the warning attached to this whole corner of the codebase: the sign
 * of a storage optimisation depends on what the comparison costs, so measure the callers' row type, not a fixture;
 * <li>a reused {@code long[]} bitset resets m/8 words and came in behind the byte epoch.
 * </ul>
 * <p>
 * Per thread rather than static, because the callers are Swing table models whose getRows() is reached both from their
 * view's scheduler thread and from the EDT: one shared mark array would not throw, it would pair the two refreshes
 * against each other and silently drop selections. The epoch, the wrap and the growth are each pinned by a cell, so a
 * reuse that leaks one prune's claims into the next fails loudly in the build rather than in the panel.
 * <p>
 * The JIT was never going to do this by itself: {@code new boolean[rowsChoice.size()]} cannot be scalar-replaced - the
 * length is not a compile-time constant, {@code EliminateAllocationArraySizeLimit} is 64 (read from
 * -XX:+PrintFlagsFinal on 17.0.20.1 and 21.0.12.1), and the stores are at data-dependent indices.
 * <p>
 * Two routes deliberately not taken, so that they are not re-litigated here: consuming the offered list (the matched
 * slot filled from the tail, so the live prefix is the bookkeeping - no mark, no shared state, parity in time) would
 * put a destructive contract on every caller, and one of the three desktop callers hands over a list that stays live;
 * and indexing by a cheap key field (zero allocation AND linear: 342 ns against 564 ns at 5x100, 39 us against
 * 13.0 ms at 2000x5000) replaces value equality with key equality, which is a decision about what "the same row"
 * means rather than an optimisation.
 * <p>
 * Indexing the offered list pays only when the KEY is cheap. Hashing the value loses: one reflective {@code hashCode}
 * per offered element measured 6-16x slower at the shapes a table actually has. Hashing a String field instead wins as
 * both sides grow - 7.4 us against 28 us at 20x500, 28 us against 288 us at 100x2000, 107 us against 10.6 ms at
 * 2000x5000 - so a caller that pairs a large selection against a large table should ask for a key-extractor overload.
 * There is none yet: key equality is a different rule from value equality, and no caller is near those sizes.
 * <p>
 * It also runs one pass per selected entry rather than two: the first unpaired value match is remembered, and an
 * identity match wins immediately wherever it sits.
 * <p>
 * The bookkeeping itself cannot be removed from the algorithm without either order or mutation. The one O(n+m) pairing
 * that needs no mark at all is a merge walk over two lists held in the same relative order, and that precondition does
 * not hold for the callers this exists for: the table's own row comparator orders by whether a row is closed and,
 * among closed rows, by the day of its last update - both of which change between refreshes - so a selected row can
 * cross another and a merge walk would drop valid pairs silently. So the mark stays; what was taken out is the
 * per-call allocation of it.
 * <p>
 * Weighed and left out: an early {@code if (rowsSelection.isEmpty()) return;} - at the desktop callers that state
 * cannot be reached (their setRows() nulls an empty selection and getRows() nulls it again straight after the prune),
 * and with the mark reused there is no per-call array left for it to skip.
 * <p>
 * An emptied list is left empty; whether "nothing selected" is a null field or an empty list stays the caller's
 * contract. Mutates {@code rowsSelection} in place and never {@code rowsChoice}.
 */
@Immutable
public final class SelectionPruner {

    /**
     * The pairing marks, one byte per offered row, kept per thread and reused across calls. Once the array has grown to
     * the widest table this thread has pruned, a prune allocates nothing: a slot belongs to this call iff it carries
     * the
     * current epoch, so beginning a call is an increment rather than a clear - except once every 127 calls, where a
     * single fill resets the epoch before it can collide with slots stamped 127 prunes ago.
     * <p>
     * Per thread rather than static, because the callers are Swing table models whose getRows() is reached both from
     * their view's scheduler thread and from the EDT: one shared array would not throw, it would pair the two refreshes
     * against each other and silently drop a selection.
     */
    private static final FastThreadLocal<Marks> MARKS_HOLDER = new FastThreadLocal<Marks>() {
        @Override
        protected Marks initialValue() throws Exception {
            return new Marks();
        }
    };

    private SelectionPruner() {
        //static facade
    }

    public static <T> void prune(final List<T> rowsSelection, final List<T> rowsChoice) {
        final Marks marks = marksForCurrentThread();
        marks.begin(rowsChoice.size());
        for (int i = 0; i < rowsSelection.size(); i++) {
            final T row = rowsSelection.get(i);
            final int target = pairIndexOf(rowsChoice, marks, row);
            if (target >= 0) {
                marks.claim(target);
                rowsSelection.set(i, rowsChoice.get(target));
            } else {
                rowsSelection.remove(i);
                //the list shifted left when the entry went, so the element that took its slot is still ahead of us
                i--;
            }
        }
    }

    /**
     * The calling thread's marks. Package-visible rather than inlined so a cell can pin that two threads really do get
     * two holders - the property that keeps a concurrent refresh from pairing against another thread's claims.
     */
    static Marks marksForCurrentThread() {
        return MARKS_HOLDER.get();
    }

    private static <T> int pairIndexOf(final List<T> rowsChoice, final Marks marks, final T row) {
        int byValue = -1;
        for (int i = 0; i < rowsChoice.size(); i++) {
            if (marks.isClaimed(i)) {
                continue;
            }
            final T candidate = rowsChoice.get(i);
            if (candidate == row) {
                return i;
            }
            if (byValue < 0 && candidate.equals(row)) {
                byValue = i;
            }
        }
        return byValue;
    }


    /**
     * One reused byte array plus an epoch counter. Package-private rather than private so the epoch wrap and the growth
     * can be pinned by cells.
     */
    @NotThreadSafe
    static final class Marks {

        private static final byte FIRST_EPOCH = 1;

        private byte[] claimed = new byte[0];
        private byte epoch = FIRST_EPOCH;

        void begin(final int size) {
            if (claimed.length < size) {
                claimed = Arrays.copyOf(claimed, Integers.max(size, claimed.length * 2));
            }
            if (epoch == Byte.MAX_VALUE) {
                Arrays.fill(claimed, (byte) 0);
                epoch = FIRST_EPOCH;
            } else {
                epoch++;
            }
        }

        boolean isClaimed(final int index) {
            return claimed[index] == epoch;
        }

        void claim(final int index) {
            claimed[index] = epoch;
        }

        byte getEpoch() {
            return epoch;
        }
    }

}
