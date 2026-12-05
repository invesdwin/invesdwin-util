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
 * The scan is deliberately linear, and what a call allocates depends on how the element compares.
 * <p>
 * Under the reflective equality this library hands every {@link de.invesdwin.util.bean.AValueObject} subclass, the
 * comparison is the cost. One comparison of a nine-field value object measured about 1 us and 4 KB (2026-12-05, this
 * box: 10,000 comparisons = 9.99 ms and 41.4 MB), because commons-lang3 3.20's EqualsBuilder copies the exclude-name
 * set into a fresh array per call, allocates its own list, re-copies the class's {@code Field[]} and a {@code Field}
 * object per field at every class level, and boxes every primitive it reads. So a 1x50 prune spends 4.4 KB there, and
 * the {@code boolean[50]} inside it is 72 B - align_up(16 + 50, 8) on this JVM (17.0.20.1); an earlier revision of
 * this comment said 56 B, which is the size of {@code boolean[40]}.
 * <p>
 * At the callers this helper was written for that picture inverts. Their row types override equals with a
 * hand-written field compare, the comparison allocates nothing, and the {@code boolean[m]} is essentially the whole of
 * what a prune puts on the heap: 72 B at m=50, 120 B at m=100, 2,016 B at m=2000, 5,016 B at m=5000.
 * <p>
 * Zero allocation is reachable three ways, measured against both fixtures (best of six rounds, every result pushed
 * through a volatile blackhole so the work and its allocation cannot be optimised away, bytes from the thread
 * allocation counter; the caller bracket is 5x100 to 100x2000, and every variant is equivalence-checked for the same
 * survivors, order and identities before its numbers are printed):
 * <ul>
 * <li>A reused {@code int[]} with an epoch counter - a slot is claimed iff {@code stamp[i] == epoch} - allocates
 * nothing in steady state and needs no clear, unlike the pooled {@code boolean[]} that measured flat (28.1 us against
 * 28.2 us at 20x500). Whether it is FASTER depends on the comparison: with the reflective fixture it won by 1.4-1.7x
 * at 5x100 across three separate JVMs (5.3-5.8 us against 7.6-9.5 us), because the array's zeroing was noise beside
 * ~4 KB of reflection garbage; with a hand-written equals it is 15-25 % SLOWER (627 ns against 564 ns at 5x100, 218 us
 * against 173 us at 100x2000, 9.7 ms against 7.8 ms at 2000x5000) - the extra int load and epoch compare per candidate
 * stop being hidden. Not added: a buffer-lifetime contract at every caller, for a sign that depends on the row type.
 * <li>No mark at all, by consuming the offered list: the matched slot is filled by the last live element (or dropped by
 * index) and the live prefix is the bookkeeping. Measured at parity with the shipped shape (1.00-1.08x) at zero steady
 * state allocation - but it destroys {@code rowsChoice}, which is legal only where the caller built that list itself.
 * Two of the three desktop callers do; one passes a list that stays live. This is the shape to reach for if those
 * bytes ever start to matter, and unlike a reused array it needs no shared state - which matters, because the same
 * model is read from the view's scheduler thread and the EDT, so a static or thread-local mark would mis-pair
 * silently rather than throw.
 * <li>Indexing the offered rows by a cheap key field, with reused epoch-stamped buckets, is zero-allocation AND
 * linear: 222 ns against 7.6-9.5 us at 5x100 on the reflective fixture, 342 ns against 564 ns at the caller shape,
 * 39 us against 13.0 ms at 2000x5000. Still not offered: key equality is a different rule from value equality.
 * </ul>
 * <p>
 * The JIT will not remove the array on its own: {@code new boolean[rowsChoice.size()]} can never be scalar-replaced.
 * The length is not a compile-time constant, {@code EliminateAllocationArraySizeLimit} is 64 (read from
 * -XX:+PrintFlagsFinal on 17.0.20.1 and 21.0.12.1 on this box), and the stores are at data-dependent indices.
 * <p>
 * Decision, so this is not re-litigated at the next reading: none of the three variants is added, and the per-call
 * {@code boolean[m]} stays. What the callers actually pay is 72 B of young garbage at a 50-row table and 2 KB at 2000
 * rows, once per selection-driven action rather than per paint, and no route buys time - the stamp is slower at the
 * caller shape, the consuming walk is parity. Each route charges more than that returns: consuming the offered list
 * puts a destructive contract on every caller; a reused buffer means static or thread-local state, which here would
 * mis-pair silently rather than fail (the same model is read from the view's scheduler thread and from the EDT, with
 * asymmetric guards on the selection field); the key index changes which rows pair. A fourth idea - skipping the mark
 * when only one row is selected, where the one-to-one rule cannot bind - was rejected for the plainest reason of all:
 * it needs a second copy of the pairing scan, and that scan (identity beats an earlier value match, first value match
 * wins, one claimed row per selected entry) is exactly the part of this class that must not fork.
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
 * There is no correct pairing that avoids per-element bookkeeping altogether WITHOUT either ordering or mutating the
 * offered list. The one O(n+m) pairing that needs no mark is a merge walk over two lists held in the same relative
 * order, and that precondition does not hold for the callers this exists for: the table's own row comparator orders by
 * whether a row is closed and, among closed rows, by the day of its last update - both of which change between
 * refreshes - so a selected row can cross another and a merge walk would drop valid pairs silently. Compacting the
 * offered list instead (the second bullet above) needs no mark and no order, at the price of consuming it.
 * <p>
 * Weighed and left out: an early {@code if (rowsSelection.isEmpty()) return;} would skip the array when nothing is
 * selected, but at the desktop callers that state cannot be reached - their setRows() nulls an empty selection and
 * getRows() nulls it again straight after the prune - so it would be a branch for an impossible case.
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
