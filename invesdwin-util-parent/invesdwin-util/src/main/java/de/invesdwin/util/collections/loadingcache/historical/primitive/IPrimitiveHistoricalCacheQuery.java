package de.invesdwin.util.collections.loadingcache.historical.primitive;

import de.invesdwin.util.collections.loadingcache.historical.query.HistoricalCacheAssertValue;
import de.invesdwin.util.time.date.FDate;

public interface IPrimitiveHistoricalCacheQuery<E extends IPrimitiveHistoricalEntry> {

    HistoricalCacheAssertValue getAssertValue();

    IPrimitiveHistoricalCacheQueryElementFilter<E> getElementFilter();

    default FDate getNextEntryHighestAllowedKeySnapshot() {
        return null;
    }

    default E getNextEntryInitialEntry() {
        return null;
    }

    default int getNextEntryInitialIterations() {
        return 0;
    }

}
