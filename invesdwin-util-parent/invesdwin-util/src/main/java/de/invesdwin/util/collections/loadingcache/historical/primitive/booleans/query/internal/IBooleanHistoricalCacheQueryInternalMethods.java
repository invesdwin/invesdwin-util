package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query.internal;

import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query.IBooleanHistoricalCacheQueryElementFilter;
import de.invesdwin.util.time.date.FDate;

public interface IBooleanHistoricalCacheQueryInternalMethods {

    BooleanHistoricalCacheAssertValue getAssertValue();

    IBooleanHistoricalCacheQueryElementFilter getElementFilter();

    default FDate getNextEntryHighestAllowedKeySnapshot() {
        return null;
    }

    default IBooleanEntry getNextEntryInitialEntry() {
        return null;
    }

    default int getNextEntryInitialIterations() {
        return 0;
    }

}
