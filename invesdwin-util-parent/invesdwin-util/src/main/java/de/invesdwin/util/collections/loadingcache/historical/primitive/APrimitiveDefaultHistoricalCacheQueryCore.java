package de.invesdwin.util.collections.loadingcache.historical.primitive;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.Collections;
import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.iterable.WrapperCloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.query.HistoricalCacheAssertValue;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDates;

@Immutable
public abstract class APrimitiveDefaultHistoricalCacheQueryCore<
        E extends IPrimitiveHistoricalEntry,
        Q extends IPrimitiveHistoricalCacheQuery<E>,
        P extends IPrimitiveHistoricalCacheInternalMethods<E>>
        implements IPrimitiveHistoricalCacheQueryCore<E, Q, P> {

    protected final P parent;

    protected APrimitiveDefaultHistoricalCacheQueryCore(final P parent) {
        this.parent = parent;
    }

    @Override
    public P getParent() {
        return parent;
    }

    @Override
    public E getEntry(final Q query, final FDate key, final HistoricalCacheAssertValue assertValue) {
        E entry = filterLoadedMissing(parent.getValuesMap().get(key));
        if (entry != null) {
            final IPrimitiveHistoricalCacheQueryElementFilter<E> elementFilter = query.getElementFilter();
            if (elementFilter != null && !elementFilter.isDisabled()) {
                FDate entryKey = entry.getKey();
                while (!elementFilter.isValid(entryKey, entry)) {
                    entry = null;
                    final FDate previousKey = parent.calculatePreviousKey(entryKey);
                    final E previousEntry = filterLoadedMissing(parent.getValuesMap().get(previousKey));
                    if (previousEntry == null) {
                        break;
                    }
                    if (previousEntry.getKey().equals(entryKey)) {
                        break;
                    }
                    entry = previousEntry;
                    entryKey = previousEntry.getKey();
                }
            }
        }
        return assertValue.assertValue(key, entry);
    }

    private E filterLoadedMissing(final E entry) {
        if (entry != null && entry.isLoaded() && !entry.isValuePresent()) {
            return null;
        }
        return entry;
    }

    @Override
    public E getPreviousEntry(final Q query, final FDate key, final int shiftBackUnits) {
        final PreviousEntryLoop loop = new PreviousEntryLoop(this, query, key, shiftBackUnits);
        //CHECKSTYLE:OFF
        while (!loop.iterationFinished()) {
            //walk until the requested shift is reached
        }
        //CHECKSTYLE:ON
        return loop.getResult();
    }

    @Override
    public IGenericIterable<E> getPreviousEntries(final Q query, final FDate key, final int shiftBackUnits) {
        final List<E> trailing = new ArrayList<>(shiftBackUnits);
        final PreviousEntryLoop loop = new PreviousEntryLoop(this, query, key, shiftBackUnits);
        for (int unitsBack = shiftBackUnits - 1; unitsBack >= 0 && !loop.iterationFinished(); unitsBack--) {
            final E value = loop.getResult();
            if (value == null) {
                break;
            }
            if (!addEntryIfKeyAllowed(trailing, value)) {
                break;
            }
        }
        Collections.reverse(trailing);
        return WrapperCloseableIterable.maybeWrap(trailing);
    }

    @Override
    public E getNextEntry(final Q query, final FDate key, final int shiftForwardUnits) {
        final NextEntryLoop loop = new NextEntryLoop(this, query, key, shiftForwardUnits);
        //CHECKSTYLE:OFF
        while (!loop.iterationFinished()) {
            //walk until the requested shift is reached
        }
        //CHECKSTYLE:ON
        return loop.getResult();
    }

    @Override
    public IGenericIterable<E> getNextEntries(final Q query, final FDate key, final int shiftForwardUnits) {
        final List<E> trailing = new ArrayList<>(shiftForwardUnits);
        final NextEntryLoop loop = new NextEntryLoop(this, query, key, shiftForwardUnits);
        for (int unitsForward = shiftForwardUnits - 1; unitsForward >= 0 && !loop.iterationFinished();
                unitsForward--) {
            final E value = loop.getResult();
            if (value == null) {
                break;
            }
            if (!addEntryIfKeyAllowed(trailing, value)) {
                break;
            }
        }
        return WrapperCloseableIterable.maybeWrap(trailing);
    }

    @Override
    public E computeEntry(final Q query, final FDate key, final HistoricalCacheAssertValue assertValue) {
        final E computedEntry = parent.newComputeEntry().evaluateGeneric(key);
        E entry = computedEntry;
        if (entry != null) {
            final IPrimitiveHistoricalCacheQueryElementFilter<E> elementFilter = query.getElementFilter();
            if (elementFilter != null && !elementFilter.isDisabled()) {
                FDate entryKey = entry.getKey();
                while (!elementFilter.isValid(entryKey, entry)) {
                    entry = null;
                    final FDate previousKey = parent.calculatePreviousKey(entryKey);
                    final E previousEntry = parent.newComputeEntry().evaluateGeneric(previousKey);
                    if (previousEntry == null) {
                        break;
                    }
                    if (previousEntry.getKey().equals(entryKey)) {
                        break;
                    }
                    if (!previousEntry.isValuePresent()) {
                        if (!elementFilter.isValid(previousEntry.getKey(), previousEntry)) {
                            break;
                        }
                    }
                    entry = previousEntry;
                    entryKey = previousEntry.getKey();
                }
            }
        }
        return assertValue.assertValue(key, entry);
    }

    @Override
    public void clear() {
        //noop: the default core retains no query window
    }

    @Override
    public void increaseMaximumSize(final int maximumSize) {
        //noop: the default core retains no query window
    }

    @Override
    public void putPreviousKey(final FDate previousKey, final FDate valueKey) {
        //noop: the default core retains no query window
    }

    private static <E extends IPrimitiveHistoricalEntry> boolean addEntryIfKeyAllowed(final List<E> entries,
            final E entry) {
        if (entries.isEmpty()) {
            return entries.add(entry);
        }
        final FDate key = entry.getKey();
        if (key.equalsNotNullSafe(entries.get(0).getKey())
                || key.equalsNotNullSafe(entries.get(entries.size() - 1).getKey())) {
            return false;
        }
        return entries.add(entry);
    }

    private final class PreviousEntryLoop {

        private final IPrimitiveHistoricalCacheQueryCore<E, Q, P> core;
        private final Q query;
        private final FDate key;
        private final int shiftBackUnits;
        private FDate previousKey;
        private E previousEntry;
        private int iterations;
        private boolean duplicateEncountered;

        PreviousEntryLoop(final IPrimitiveHistoricalCacheQueryCore<E, Q, P> core, final Q query,
                final FDate key, final int shiftBackUnits) {
            this.core = core;
            this.query = query;
            this.key = key;
            this.previousKey = key;
            this.shiftBackUnits = shiftBackUnits;
        }

        boolean iterationFinished() {
            if (iterations <= shiftBackUnits) {
                if (!duplicateEncountered) {
                    final FDate previousPreviousKey;
                    if (iterations == 0) {
                        previousPreviousKey = previousKey;
                    } else {
                        final IIndexedPrimitiveHistoricalEntry indexedPreviousEntry = previousEntry instanceof IIndexedPrimitiveHistoricalEntry
                                && previousKey.equalsNotNullSafe(previousEntry.getKey())
                                        ? (IIndexedPrimitiveHistoricalEntry) previousEntry
                                        : null;
                        final boolean memoized = indexedPreviousEntry != null
                                && indexedPreviousEntry.isPrevKeyComputed();
                        if (memoized) {
                            previousPreviousKey = indexedPreviousEntry.getMemoizedPrevKey();
                        } else {
                            previousPreviousKey = core.getParent().calculatePreviousKey(previousKey);
                        }
                    }
                    if (previousPreviousKey == null) {
                        return true;
                    }
                    final E potentialPreviousPreviousEntry = core.getEntry(query,
                            previousPreviousKey, HistoricalCacheAssertValue.ASSERT_VALUE_WITH_FUTURE);
                    final E previousPreviousEntry;
                    if (potentialPreviousPreviousEntry != null) {
                        previousPreviousEntry = query.getAssertValue()
                                .assertValue(key, potentialPreviousPreviousEntry);
                    } else {
                        previousPreviousEntry = null;
                    }
                    if (previousPreviousEntry == null) {
                        if (previousKey.equalsNotNullSafe(key)) {
                            previousEntry = null;
                        }
                        return true;
                    } else {
                        final FDate actualPreviousPreviousKey = previousPreviousEntry.getKey();
                        if (iterations > 0 && actualPreviousPreviousKey.equalsNotNullSafe(previousKey)) {
                            duplicateEncountered = true;
                        }
                        previousKey = actualPreviousPreviousKey;
                        previousEntry = previousPreviousEntry;
                    }
                }
                iterations++;
                return false;
            }
            return true;
        }

        E getResult() {
            return previousEntry;
        }

    }

    private final class NextEntryLoop {

        private final IPrimitiveHistoricalCacheQueryCore<E, Q, P> core;
        private final Q query;
        private final FDate key;
        private final int shiftForwardUnits;
        private FDate to;
        private FDate nextKey;
        private E nextEntry;
        private int iterations;
        private boolean duplicateEncountered;

        NextEntryLoop(final IPrimitiveHistoricalCacheQueryCore<E, Q, P> core, final Q query,
                final FDate key, final int shiftForwardUnits) {
            this.core = core;
            this.query = query;
            this.key = key;
            this.nextKey = key;
            this.shiftForwardUnits = shiftForwardUnits;
            this.iterations = query.getNextEntryInitialIterations();
            this.nextEntry = query.getNextEntryInitialEntry();
        }

        private FDate getTo() {
            if (to == null) {
                final FDate snapshot = query.getNextEntryHighestAllowedKeySnapshot();
                if (snapshot != null) {
                    to = snapshot;
                } else {
                    to = FDates.min(FDates.MAX_DATE, core.getParent().getHighestAllowedKey(true));
                }
            }
            return to;
        }

        boolean iterationFinished() {
            if (iterations <= shiftForwardUnits) {
                if (!duplicateEncountered) {
                    final FDate nextNextKey;
                    if (iterations == 0) {
                        nextNextKey = nextKey;
                    } else if (nextKey.isAfterOrEqualToNotNullSafe(getTo())) {
                        return true;
                    } else {
                        final IIndexedPrimitiveHistoricalEntry indexedNextEntry = nextEntry instanceof IIndexedPrimitiveHistoricalEntry
                                && nextKey.equalsNotNullSafe(nextEntry.getKey())
                                        ? (IIndexedPrimitiveHistoricalEntry) nextEntry
                                        : null;
                        final boolean memoized = indexedNextEntry != null
                                && indexedNextEntry.isNextKeyComputed();
                        if (memoized) {
                            nextNextKey = indexedNextEntry.getMemoizedNextKey();
                        } else {
                            nextNextKey = core.getParent().calculateNextKey(nextKey);
                        }
                    }
                    if (nextNextKey == null) {
                        return true;
                    }
                    final E potentialNextNextEntry = core.getEntry(query, nextNextKey,
                            HistoricalCacheAssertValue.ASSERT_VALUE_WITH_FUTURE);
                    final E nextNextEntry;
                    if (potentialNextNextEntry != null) {
                        nextNextEntry = query.getAssertValue().assertValue(key, potentialNextNextEntry);
                    } else {
                        nextNextEntry = null;
                    }
                    if (nextNextEntry == null) {
                        nextEntry = null;
                        return true;
                    } else {
                        final FDate actualNextNextKey = nextNextEntry.getKey();
                        if (iterations > 0 && actualNextNextKey.equalsNotNullSafe(nextKey)) {
                            duplicateEncountered = true;
                        }
                        nextKey = actualNextNextKey;
                        nextEntry = nextNextEntry;
                    }
                }
                iterations++;
                return false;
            }
            return true;
        }

        E getResult() {
            return nextEntry;
        }

    }

}
