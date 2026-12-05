package de.invesdwin.util.collections.list;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.bean.AValueObject;

/**
 * The pairing in {@link SelectionPruner}: a view's remembered selection against the elements it currently offers.
 * <p>
 * Two hazards, both index decisions, that the desktop copies of this walk each got wrong in a different way: removal by
 * value ({@code List.remove(Object)}) when the row types compare by reflection over their fields
 * ({@code AValueObject}), so a value-equal twin earlier in the list can be dropped in place of the row that actually
 * went; and an ascending walk that shrinks the list without stepping back, so the element that slid into the slot is
 * never examined and keeps a stale instance instead of being re-pointed at the live one.
 * <p>
 * Offline cells for the library helper: the pairing is generic over the element type, so the fixtures are plain
 * {@link de.invesdwin.util.bean.AValueObject}s. Identity assertions throughout - {@code containsExactly} cannot tell a
 * value-equal twin from the live element, which is precisely the bug being pinned.
 */
@NotThreadSafe
public class SelectionPrunerTest {

    @Test
    public void aGoneRowDoesNotHideItsSuccessor() {
        final Item a = new Item("a");
        final Item bGone = new Item("b");
        final Item cStale = new Item("c");
        final Item cLive = new Item("c");

        final List<Item> selection = mutableListOf(a, bGone, cStale);
        SelectionPruner.prune(selection, mutableListOf(a, cLive));

        Assertions.assertThat(selection).hasSize(2);
        Assertions.assertThat(selection.get(0)).as("the survivor keeps its live instance").isSameAs(a);
        //the walk skipped the element that slid into the vacated slot, so the panel kept the stale row:
        Assertions.assertThat(selection.get(1)).as("c must be re-pointed at the live row").isSameAs(cLive);
    }

    @Test
    public void aValueEqualTwinIsNotRemovedInPlaceOfTheRowThatWent() {
        final Item live = new Item("x");
        final Item stale = new Item("x"); //value-equal to live (AValueObject compares fields by reflection), gone

        final List<Item> selection = mutableListOf(live, stale);
        SelectionPruner.prune(selection, mutableListOf(live));

        Assertions.assertThat(selection).hasSize(1);
        //removing by value takes the FIRST equal element - the live one - and leaves the stale row selected:
        Assertions.assertThat(selection.get(0)).as("the live row must survive, not its twin").isSameAs(live);
    }

    @Test
    public void aRowRebuiltByTheRefreshIsRePointedRatherThanDropped() {
        //this is why value matching has to stay: a refresh replaces the row instance, and the selection must follow it
        final Item oldA = new Item("a");
        final Item liveA = new Item("a");
        final List<Item> selection = mutableListOf(oldA);
        SelectionPruner.prune(selection, mutableListOf(liveA));
        Assertions.assertThat(selection).hasSize(1);
        Assertions.assertThat(selection.get(0)).as("the selection follows the rebuilt row").isSameAs(liveA);
    }

    @Test
    public void oneOfferedRowIsNeverPairedTwice() {
        //the pairing is one-to-one: two selected entries of the same value with only one such row offered must leave
        //one selection entry, not a duplicated reference to the same live row
        final Item first = new Item("y");
        final Item second = new Item("y");
        final Item live = new Item("y");
        final List<Item> selection = mutableListOf(first, second);
        SelectionPruner.prune(selection, mutableListOf(live));
        Assertions.assertThat(selection).as("only one y row is offered").hasSize(1);
        Assertions.assertThat(selection.get(0)).isSameAs(live);
    }

    @Test
    public void everyGoneRowIsDroppedInOnePass() {
        final Item a = new Item("a");
        final Item bStale = new Item("b");
        final Item c = new Item("c");
        final Item dStale = new Item("d");
        final Item bLive = new Item("b");
        final Item dLive = new Item("d");

        final List<Item> selection = mutableListOf(a, bStale, c, dStale);
        SelectionPruner.prune(selection, mutableListOf(bLive, dLive));

        Assertions.assertThat(selection).hasSize(2);
        Assertions.assertThat(selection.get(0)).isSameAs(bLive);
        Assertions.assertThat(selection.get(1)).isSameAs(dLive);
    }

    @Test
    public void anEmptyChoiceListLeavesNothingSelected() {
        final List<Item> selection = mutableListOf(new Item("a"), new Item("b"), new Item("c"));
        SelectionPruner.prune(selection, mutableListOf());
        //the old walk dropped a and c but ran off the shrinking bound, leaving one stale row behind:
        Assertions.assertThat(selection).as("no row may survive an empty choice list").isEmpty();
    }

    @Test
    public void aSelectionThatStillMatchesIsLeftInOrder() {
        final Item a = new Item("a");
        final Item b = new Item("b");
        final List<Item> selection = mutableListOf(a, b);
        SelectionPruner.prune(selection, mutableListOf(a, b));
        Assertions.assertThat(selection).hasSize(2);
        Assertions.assertThat(selection.get(0)).isSameAs(a);
        Assertions.assertThat(selection.get(1)).isSameAs(b);
    }

    @Test
    public void anInstanceStillOfferedIsPairedWithItselfRatherThanAnEqualTwin() {
        //identity wins wherever a value match sits earlier: offered [x1, x2] are equal but distinct, the selection
        //holds x2 then x1 - pairing them the other way round would swap two live rows the panel can tell apart
        final Item x1 = new Item("x");
        final Item x2 = new Item("x");
        final List<Item> selection = mutableListOf(x2, x1);
        SelectionPruner.prune(selection, mutableListOf(x1, x2));
        Assertions.assertThat(selection).hasSize(2);
        Assertions.assertThat(selection.get(0)).as("x2 pairs with the offered x2").isSameAs(x2);
        Assertions.assertThat(selection.get(1)).as("x1 pairs with the offered x1").isSameAs(x1);
    }

    /**
     * The marks are reused across calls, so each call must start on a fresh epoch: without that, the second prune
     * below would find the rows the first one claimed and drop the selection.
     */
    @Test
    public void aSecondPruneOnTheSameThreadDoesNotInheritTheFirstMarks() {
        final Item liveA = new Item("a");
        final Item liveB = new Item("b");
        final List<Item> offered = mutableListOf(liveA, liveB);
        for (int pass = 0; pass < 3; pass++) {
            final List<Item> selection = mutableListOf(new Item("a"), new Item("b"));
            SelectionPruner.prune(selection, offered);
            Assertions.assertThat(selection).as("pass " + Integer.valueOf(pass)).hasSize(2);
            Assertions.assertThat(selection.get(0)).isSameAs(liveA);
            Assertions.assertThat(selection.get(1)).isSameAs(liveB);
        }
    }

    /**
     * Per thread, not per JVM: two threads get two mark holders. With one shared holder the cell below still passes
     * (the epoch separates sequential calls), so what is pinned here is the identity of the state, which is the
     * property the concurrent refresh case depends on - and a wrong answer there mis-pairs silently rather than
     * throwing.
     */
    @Test
    public void eachThreadGetsItsOwnMarks() throws Exception {
        final SelectionPruner.Marks here = SelectionPruner.marksForCurrentThread();
        Assertions.assertThat(here).isNotNull();
        final java.util.concurrent.atomic.AtomicReference<SelectionPruner.Marks> other =
                new java.util.concurrent.atomic.AtomicReference<SelectionPruner.Marks>();
        final Thread thread = new Thread(() -> other.set(SelectionPruner.marksForCurrentThread()));
        thread.start();
        thread.join();
        Assertions.assertThat(other.get())
                .as("a shared holder would let one thread's claims hide another's rows")
                .isNotSameAs(here);
    }

    /**
     * The epoch is a byte advanced once per prune, so a stamp left 256 prunes ago WOULD come back around. The reset in
     * begin() is what prevents that, and this pins it directly on the holder rather than through prune: claim every
     * slot, then advance the epoch the way begin() does until its value repeats, and nothing may still read claimed.
     * A reset that is missing fails here; a run through prune cannot show it, because the correct cycle is shorter
     * than a byte's.
     */
    @Test
    public void theEpochWrapClearsStaleStamps() {
        final SelectionPruner.Marks marks = new SelectionPruner.Marks();
        marks.begin(3);
        final byte firstEpoch = marks.getEpoch();
        marks.claim(0);
        marks.claim(1);
        marks.claim(2);
        Assertions.assertThat(marks.isClaimed(0)).isTrue();

        int advances = 0;
        while (advances < 400) {
            marks.begin(3);
            advances++;
            if (marks.getEpoch() == firstEpoch) {
                break;
            }
        }
        Assertions.assertThat(advances).as("the epoch came back to its own value within a byte cycle")
                .isLessThan(400);
        Assertions.assertThat(marks.isClaimed(0))
                .as("a stamp this old must have been cleared by the wrap, not re-read as a claim")
                .isFalse();
        Assertions.assertThat(marks.isClaimed(1)).isFalse();
        Assertions.assertThat(marks.isClaimed(2)).isFalse();
    }

    /**
     * And through the real entry point: a long run of prunes keeps pairing, i.e. the reuse never leaks across calls.
     */
    @Test
    public void aLongRunOfPrunesStillPairsEverything() {
        final Item a = new Item("a");
        final Item b = new Item("b");
        final List<Item> offered = mutableListOf(a, b);
        for (int pass = 0; pass < 300; pass++) {
            final List<Item> selection = mutableListOf(new Item("a"), new Item("b"));
            SelectionPruner.prune(selection, offered);
            Assertions.assertThat(selection).as("pass " + Integer.valueOf(pass)).hasSize(2);
            Assertions.assertThat(selection.get(0)).isSameAs(a);
            Assertions.assertThat(selection.get(1)).isSameAs(b);
        }
    }

    /**
     * The reused array grows to the widest table this thread prunes; a wider one after it must still be marked
     * correctly rather than run off its end.
     */
    @Test
    public void aWiderTableThanTheLastOneIsStillMarkedCorrectly() {
        final Item small = new Item("s");
        SelectionPruner.prune(mutableListOf(new Item("s")), mutableListOf(small));
        final Item[] wide = new Item[200];
        for (int i = 0; i < wide.length; i++) {
            wide[i] = new Item("w" + Integer.toString(i));
        }
        final List<Item> offeredWide = mutableListOf(wide);
        final List<Item> selection = mutableListOf(new Item("w199"), new Item("w0"));
        SelectionPruner.prune(selection, offeredWide);
        Assertions.assertThat(selection).hasSize(2);
        Assertions.assertThat(selection.get(0)).isSameAs(wide[199]);
        Assertions.assertThat(selection.get(1)).isSameAs(wide[0]);
    }

    private static boolean selectionIdentity(final List<Item> offered, final Item first, final Item second) {
        return offered.get(0) == first && offered.get(1) == second;
    }

    private static List<Item> mutableListOf(final Item... rows) {
        final List<Item> out = new ArrayList<Item>();
        for (final Item row : rows) {
            out.add(row);
        }
        return out;
    }

    /**
     * Stands in for a table row: a value object, so two instances with the same field values compare equal while
     * remaining distinct identities - which is exactly what makes removal by value the wrong operation here.
     */
    @NotThreadSafe
    private static final class Item extends AValueObject {
        private final String id;

        private Item(final String id) {
            this.id = id;
        }
    }

}
