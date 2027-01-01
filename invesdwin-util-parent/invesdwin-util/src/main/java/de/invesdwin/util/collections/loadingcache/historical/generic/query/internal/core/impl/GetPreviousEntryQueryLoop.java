package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.impl;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.IndexedGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.GenericHistoricalCacheAssertValue;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.IGenericHistoricalCacheQueryCore;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.IGenericHistoricalCacheQueryInternalMethods;
import de.invesdwin.util.time.date.FDate;

@NotThreadSafe
public class GetPreviousEntryQueryLoop<V> {

    private final IGenericHistoricalCacheQueryCore<V> core;
    private final FDate key;
    private FDate previousKey = null;
    private IGenericHistoricalEntry<V> previousEntry = null;
    private int iterations = 0;
    private final int shiftBackUnits;
    private final IGenericHistoricalCacheQueryInternalMethods<V> query;
    private boolean duplicateEncountered = false;

    public GetPreviousEntryQueryLoop(final IGenericHistoricalCacheQueryCore<V> core,
            final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key, final int shiftBackUnits) {
        this.core = core;
        this.query = query;
        this.key = key;
        this.previousKey = key;
        this.shiftBackUnits = shiftBackUnits;
    }

    public void setIterations(final int iterations) {
        this.iterations = iterations;
    }

    public boolean iterationFinished() {
        if (iterations <= shiftBackUnits) {
            if (!duplicateEncountered) {
                /*
                 * if key of value == key, the same key would be returned on the next call
                 * 
                 * we decrement by one unit to get the previous key
                 */
                final FDate previousPreviousKey;
                if (iterations == 0) {
                    previousPreviousKey = previousKey;
                } else {
                    final IndexedGenericHistoricalEntry<V> indexedPreviousEntry = previousEntry instanceof IndexedGenericHistoricalEntry
                            && previousKey.equalsNotNullSafe(previousEntry.getKey())
                                    ? (IndexedGenericHistoricalEntry<V>) previousEntry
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
                //the key of the value is the relevant one
                final IGenericHistoricalEntry<V> potentialPreviousPreviousEntry = core.getEntry(query, previousPreviousKey,
                        GenericHistoricalCacheAssertValue.ASSERT_VALUE_WITH_FUTURE);
                final IGenericHistoricalEntry<V> previousPreviousEntry;
                if (potentialPreviousPreviousEntry != null) {
                    previousPreviousEntry = query.getAssertValue()
                            .assertValue(core.getParent(), key, potentialPreviousPreviousEntry);
                } else {
                    previousPreviousEntry = null;
                }
                if (previousPreviousEntry == null) {
                    if (previousKey.equalsNotNullSafe(key)) {
                        previousEntry = null;
                        return true;
                    } else {
                        return true;
                    }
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

    public IGenericHistoricalEntry<V> getResult() {
        return previousEntry;
    }

    public int getIterations() {
        return iterations;
    }

}
