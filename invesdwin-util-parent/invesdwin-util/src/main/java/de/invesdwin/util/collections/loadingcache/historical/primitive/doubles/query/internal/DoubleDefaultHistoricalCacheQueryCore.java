package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.internal;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.Collections;
import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.iterable.WrapperCloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IndexedDoubleHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.DisabledDoubleHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.IDoubleHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.IDoubleHistoricalCacheQueryElementFilter;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDates;

@Immutable
public class DoubleDefaultHistoricalCacheQueryCore implements IDoubleHistoricalCacheQueryCore {

    private final IDoubleHistoricalCacheInternalMethods parent;

    public DoubleDefaultHistoricalCacheQueryCore(final IDoubleHistoricalCacheInternalMethods parent) {
        this.parent = parent;
    }

    @Override
    public IDoubleHistoricalCacheInternalMethods getParent() {
        return parent;
    }

    @Override
    public IDoubleHistoricalEntry getEntry(final IDoubleHistoricalCacheQuery query, final FDate key,
            final DoubleHistoricalCacheAssertValue assertValue) {
        IDoubleHistoricalEntry entry = parent.getValuesMap().get(key);
        if (entry != null) {
            final IDoubleHistoricalCacheQueryElementFilter elementFilter = query.getElementFilter();
            if (elementFilter != null && !(elementFilter instanceof DisabledDoubleHistoricalCacheQueryElementFilter)) {
                FDate entryKey = entry.getKey();
                while (!elementFilter.isValid(entryKey, entry)) {
                    entry = null;
                    final FDate previousKey = parent.calculatePreviousKey(entryKey);
                    final IDoubleHistoricalEntry previousEntry = parent.getValuesMap().get(previousKey);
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
        return assertValue.assertValue(parent, key, entry);
    }

    @Override
    public double getValue(final IDoubleHistoricalCacheQuery query, final FDate key,
            final DoubleHistoricalCacheAssertValue assertValue) {
        if (key == null) {
            return Double.NaN;
        }
        final IDoubleHistoricalEntry entry = getEntry(query, key, assertValue);
        if (entry == null || !entry.isValuePresent()) {
            return Double.NaN;
        }
        return entry.getDoubleValue();
    }

    @Override
    public IDoubleHistoricalEntry getPreviousEntry(final IDoubleHistoricalCacheQuery query, final FDate key,
            final int shiftBackUnits) {
        final PreviousEntryLoop loop = new PreviousEntryLoop(this, query, key, shiftBackUnits);
        //CHECKSTYLE:OFF
        while (!loop.iterationFinished()) {
            //walk until the requested shift is reached
        }
        //CHECKSTYLE:ON
        return loop.getResult();
    }

    @Override
    public ICloseableIterable<IDoubleHistoricalEntry> getPreviousEntries(final IDoubleHistoricalCacheQuery query,
            final FDate key, final int shiftBackUnits) {
        final List<IDoubleHistoricalEntry> trailing = new ArrayList<>(shiftBackUnits);
        final PreviousEntryLoop loop = new PreviousEntryLoop(this, query, key, shiftBackUnits);
        for (int unitsBack = shiftBackUnits - 1; unitsBack >= 0 && !loop.iterationFinished(); unitsBack--) {
            final IDoubleHistoricalEntry value = loop.getResult();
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
    public IDoubleHistoricalEntry getNextEntry(final IDoubleHistoricalCacheQuery query, final FDate key,
            final int shiftForwardUnits) {
        final NextEntryLoop loop = new NextEntryLoop(this, query, key, shiftForwardUnits);
        //CHECKSTYLE:OFF
        while (!loop.iterationFinished()) {
            //walk until the requested shift is reached
        }
        //CHECKSTYLE:ON
        return loop.getResult();
    }

    @Override
    public ICloseableIterable<IDoubleHistoricalEntry> getNextEntries(final IDoubleHistoricalCacheQuery query,
            final FDate key, final int shiftForwardUnits) {
        final List<IDoubleHistoricalEntry> trailing = new ArrayList<>(shiftForwardUnits);
        final NextEntryLoop loop = new NextEntryLoop(this, query, key, shiftForwardUnits);
        for (int unitsForward = shiftForwardUnits - 1; unitsForward >= 0 && !loop.iterationFinished();
                unitsForward--) {
            final IDoubleHistoricalEntry value = loop.getResult();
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
    public IDoubleHistoricalEntry computeEntry(final IDoubleHistoricalCacheQuery query, final FDate key,
            final DoubleHistoricalCacheAssertValue assertValue) {
        final IDoubleHistoricalEntry computedEntry = parent.newComputeEntry().evaluateGeneric(key);
        IDoubleHistoricalEntry entry = computedEntry;
        if (entry != null) {
            final IDoubleHistoricalCacheQueryElementFilter elementFilter = query.getElementFilter();
            if (elementFilter != null && !(elementFilter instanceof DisabledDoubleHistoricalCacheQueryElementFilter)) {
                FDate entryKey = entry.getKey();
                while (!elementFilter.isValid(entryKey, entry)) {
                    entry = null;
                    final FDate previousKey = parent.calculatePreviousKey(entryKey);
                    final IDoubleHistoricalEntry previousEntry = parent.newComputeEntry().evaluateGeneric(previousKey);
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
        return assertValue.assertValue(parent, key, entry);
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
    public void putPrevious(final FDate previousKey, final double value, final FDate valueKey) {
        //noop: the default core retains no query window
    }

    @Override
    public void putPreviousKey(final FDate previousKey, final FDate valueKey) {
        //noop: the default core retains no query window
    }

    private static boolean addEntryIfKeyAllowed(final List<IDoubleHistoricalEntry> entries,
            final IDoubleHistoricalEntry entry) {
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

    private static final class PreviousEntryLoop {

        private final IDoubleHistoricalCacheQueryCore core;
        private final IDoubleHistoricalCacheQuery query;
        private final FDate key;
        private final int shiftBackUnits;
        private FDate previousKey;
        private IDoubleHistoricalEntry previousEntry;
        private int iterations;
        private boolean duplicateEncountered;

        PreviousEntryLoop(final IDoubleHistoricalCacheQueryCore core, final IDoubleHistoricalCacheQuery query,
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
                        final IndexedDoubleHistoricalEntry indexedPreviousEntry =
                                previousEntry instanceof IndexedDoubleHistoricalEntry
                                        && previousKey.equalsNotNullSafe(previousEntry.getKey())
                                                ? (IndexedDoubleHistoricalEntry) previousEntry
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
                    final IDoubleHistoricalEntry potentialPreviousPreviousEntry = core.getEntry(query,
                            previousPreviousKey, DoubleHistoricalCacheAssertValue.WITH_FUTURE);
                    final IDoubleHistoricalEntry previousPreviousEntry;
                    if (potentialPreviousPreviousEntry != null) {
                        previousPreviousEntry = query.getAssertValue()
                                .assertValue(core.getParent(), key, potentialPreviousPreviousEntry);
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

        IDoubleHistoricalEntry getResult() {
            return previousEntry;
        }

    }

    private static final class NextEntryLoop {

        private final IDoubleHistoricalCacheQueryCore core;
        private final IDoubleHistoricalCacheQuery query;
        private final FDate key;
        private final int shiftForwardUnits;
        private FDate to;
        private FDate nextKey;
        private IDoubleHistoricalEntry nextEntry;
        private int iterations;
        private boolean duplicateEncountered;

        NextEntryLoop(final IDoubleHistoricalCacheQueryCore core, final IDoubleHistoricalCacheQuery query,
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
                        final IndexedDoubleHistoricalEntry indexedNextEntry =
                                nextEntry instanceof IndexedDoubleHistoricalEntry
                                        && nextKey.equalsNotNullSafe(nextEntry.getKey())
                                                ? (IndexedDoubleHistoricalEntry) nextEntry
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
                    final IDoubleHistoricalEntry potentialNextNextEntry = core.getEntry(query, nextNextKey,
                            DoubleHistoricalCacheAssertValue.WITH_FUTURE);
                    final IDoubleHistoricalEntry nextNextEntry;
                    if (potentialNextNextEntry != null) {
                        nextNextEntry = query.getAssertValue().assertValue(core.getParent(), key,
                                potentialNextNextEntry);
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

        IDoubleHistoricalEntry getResult() {
            return nextEntry;
        }

    }

}
