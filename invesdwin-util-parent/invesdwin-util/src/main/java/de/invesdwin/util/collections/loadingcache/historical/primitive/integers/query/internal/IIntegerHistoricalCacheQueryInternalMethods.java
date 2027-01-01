package de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query.internal;

import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query.IIntegerHistoricalCacheQueryElementFilter;
import de.invesdwin.util.time.date.FDate;

public interface IIntegerHistoricalCacheQueryInternalMethods {

    IntegerHistoricalCacheAssertValue getAssertValue();

    IIntegerHistoricalCacheQueryElementFilter getElementFilter();

    default FDate getNextEntryHighestAllowedKeySnapshot() {
        return null;
    }

    default IIntegerHistoricalEntry getNextEntryInitialEntry() {
        return null;
    }

    default int getNextEntryInitialIterations() {
        return 0;
    }

}
