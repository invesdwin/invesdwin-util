package de.invesdwin.util.collections.loadingcache.historical.generic.query.core;

import de.invesdwin.util.collections.loadingcache.historical.query.HistoricalCacheAssertValue;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryElementFilter;
import de.invesdwin.util.time.date.FDate;

public interface IGenericHistoricalCacheQueryInternalMethods<V> {

    HistoricalCacheAssertValue getAssertValue();

    IGenericHistoricalCacheQueryElementFilter<V> getElementFilter();

    default FDate getNextEntryHighestAllowedKeySnapshot() {
        return null;
    }

    default IGenericHistoricalEntry<V> getNextEntryInitialEntry() {
        return null;
    }

    default int getNextEntryInitialIterations() {
        return 0;
    }

}
