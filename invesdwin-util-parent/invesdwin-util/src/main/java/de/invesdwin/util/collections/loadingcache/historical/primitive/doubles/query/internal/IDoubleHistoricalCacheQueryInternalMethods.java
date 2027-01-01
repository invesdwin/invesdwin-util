package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.internal;

import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.IDoubleHistoricalCacheQueryElementFilter;
import de.invesdwin.util.time.date.FDate;

public interface IDoubleHistoricalCacheQueryInternalMethods {

    DoubleHistoricalCacheAssertValue getAssertValue();

    IDoubleHistoricalCacheQueryElementFilter getElementFilter();

    default FDate getNextEntryHighestAllowedKeySnapshot() {
        return null;
    }

    default IDoubleEntry getNextEntryInitialEntry() {
        return null;
    }

    default int getNextEntryInitialIterations() {
        return 0;
    }

}
