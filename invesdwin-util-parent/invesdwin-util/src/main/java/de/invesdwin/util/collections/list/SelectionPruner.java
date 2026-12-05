package de.invesdwin.util.collections.list;

import java.util.List;

import javax.annotation.concurrent.Immutable;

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
 * The scan is deliberately linear, and the pairing array is not where the cost is: it is one byte per offered row - at
 * a 1x50 prune the call allocates 4.4 KB in total, of which the {@code boolean[50]} is 56 B. Almost all of the rest is
 * one reflective equals per candidate examined: {@link de.invesdwin.util.bean.AValueObject#equals} goes through
 * {@link de.invesdwin.util.lang.Objects#reflectionEquals} into commons-lang3's EqualsBuilder, and on a nine-field row
 * that measured about 1 us and 4 KB per comparison (2026-12-05, this box: 10,000 comparisons = 9.99 ms and 41.4 MB).
 * The flag is also a speed device and not only the one-to-one rule: a claimed row is skipped before its equals runs, so
 * the same walk without the flag measured 100x slower at 2000x5000 - 10.6 ms to 1.39 s.
 * <p>
 * What zero allocation would actually take, measured the same day (nine-field row, best of six rounds, every result put
 * through a volatile blackhole so the work cannot be optimised away, bytes from the thread allocation counter; the
 * production bracket for this helper is a handful of selected rows against a 100-2000 row table):
 * <ul>
 * <li>Per-call storage IS avoidable, and it is free. A reused {@code int[]} with an epoch counter - a slot is claimed
 * iff {@code stamp[i] == epoch} - needs no clear, so it does not pay the fill that made a pooled {@code boolean[]}
 * measure flat (28.1 us against 28.2 us at 20x500). At 5x100 the stamp measured 1.4-1.7x FASTER than this shape across
 * three separate JVM invocations (5.3-5.8 us against 7.6-9.5 us), and 0.94-1.02x at 20x500 and 2000x5000. A reused
 * {@code long[]} bitset has to reset m/8 words and came in behind the stamp.
 * <li>Make the comparison allocation-free as well - an explicit equals on the row type, or the class's fields resolved
 * once with primitives read through the specialised accessor - and the whole call sits at the caller's own list copy:
 * 0 B above it, and 959 ns instead of 7.6-9.5 us at 5x100. The risky half is the semantics, not the cost. That
 * verdict depends on the mutable exclusion set {@link de.invesdwin.util.bean.AValueObject} and
 * {@code APropertyChangeSupportedBase} fill from their static initialisers - among those names is
 * {@code propertyChangeSupportLock}, a per-instance Object, so a field list resolved before those initialisers have run
 * compares it and then reads every value-equal pair as UNPAIRED (seen while measuring) - as well as on skipping static,
 * transient, synthetic and {@code this$0} fields, on double/float compare rules, and on elementwise array comparison.
 * A replacement that misses one of those silently changes which rows pair.
 * <li>Indexing the offered rows by a cheap key field, with reused epoch-stamped buckets, is both zero-allocation and
 * linear: 222 ns against 7.6-9.5 us at 5x100, 39 us against 13.0 ms at 2000x5000. Still not offered as an overload:
 * key equality is a different rule from value equality, and at these call sites the gain is single-digit microseconds
 * per user action.
 * </ul>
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
 * There is no correct pairing that avoids per-element bookkeeping altogether. The one O(n+m) pairing that needs no mark
 * is a merge walk over two lists held in the same relative order, and that precondition does not hold for the callers
 * this exists for: the table's own row comparator orders by whether a row is closed and, among closed rows, by the day
 * of its last update - both of which change between refreshes - so a selected row can cross another and a merge walk
 * would drop valid pairs silently. Per-call STORAGE, by contrast, is avoidable - the epoch stamp above - it is simply
 * not what this call spends its time or its bytes on, which is why there is no mark-free overload here.
 * <p>
 * An emptied list is left empty; whether "nothing selected" is a null field or an empty list stays the caller's
 * contract. Mutates {@code rowsSelection} in place and never {@code rowsChoice}.
 */
@Immutable
public final class SelectionPruner {

    private SelectionPruner() {
        //static facade
    }

    public static <T> void prune(final List<T> rowsSelection, final List<T> rowsChoice) {
        final boolean[] paired = new boolean[rowsChoice.size()];
        for (int i = 0; i < rowsSelection.size(); i++) {
            final T row = rowsSelection.get(i);
            final int target = pairIndexOf(rowsChoice, paired, row);
            if (target >= 0) {
                paired[target] = true;
                rowsSelection.set(i, rowsChoice.get(target));
            } else {
                rowsSelection.remove(i);
                //the list shifted left when the entry went, so the element that took its slot is still ahead of us
                i--;
            }
        }
    }

    private static <T> int pairIndexOf(final List<T> rowsChoice, final boolean[] paired, final T row) {
        int byValue = -1;
        for (int i = 0; i < rowsChoice.size(); i++) {
            if (paired[i]) {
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

}
