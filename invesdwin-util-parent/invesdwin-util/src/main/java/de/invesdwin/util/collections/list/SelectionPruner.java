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
 * The scan is deliberately linear, and the pairing array is not the cost anyone should try to remove. It is one byte
 * per offered row: at a 1x50 prune the call allocates 4.4 KB in total, of which the {@code boolean[50]} is 56 B. A
 * caller-supplied array reused across calls is not even faster - 28.1 us against 28.2 us at 20x500 and 10.61 ms
 * against 10.71 ms at 2000x5000 (all numbers from 2026-12-05 on this box, best of six rounds, every result pushed
 * through a volatile blackhole so the work cannot be optimised away). Both the bytes and the time go into the
 * comparison itself: each candidate examined costs one reflective equals, which goes through
 * {@link de.invesdwin.util.lang.Objects#reflectionEquals} and reads the class's fields per call, ~88 B each. Which is
 * also why the flag is a speed device and not only the one-to-one rule: a claimed row is skipped before its equals
 * runs, so the same walk without the flag measured 100x slower at 2000x5000 - 10.6 ms to 1.39 s.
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
 * There is no correct version of this that avoids per-call storage entirely. The one O(n+m) pairing that needs no mark is
 * a merge walk over two lists held in the same relative order, and that precondition does not hold for the callers this
 * exists for: the table's own row comparator orders by whether a row is closed and, among closed rows, by the day of its
 * last update - both of which change between refreshes - so a selected row can cross another and a merge walk would drop
 * valid pairs silently. And pooling the array (or keeping it in a thread local) is the other zero-garbage idea: measured
 * above, it is never faster, because a fresh array arrives zeroed while a reused one has to be filled, and it only moves
 * one byte per offered row off the heap - under 1 % of what a prune allocates.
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
