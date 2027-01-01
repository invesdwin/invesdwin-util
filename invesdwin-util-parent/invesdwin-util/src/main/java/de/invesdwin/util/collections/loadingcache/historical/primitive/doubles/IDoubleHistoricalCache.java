package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles;

import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.IDoubleHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.IFDateProvider;

public interface IDoubleHistoricalCache extends IBaseHistoricalCache {

    IDoubleHistoricalCachePutProvider getPutProvider();

    IDoubleHistoricalCacheExtractKeyProvider getExtractKeyProvider();

    FDate extractKey(IFDateProvider key, double value);

    IDoubleHistoricalCacheShiftKeyProvider getShiftKeyProvider();

    IDoubleHistoricalCacheQuery query();

    IDoubleEntry getEntryIfPresentUnadjusted(FDate key);

    void remove(FDate key);

    IDoubleEntry putEntry(FDate key, double value, boolean notifyPutListeners);

    IDoubleEntry putMissingEntry(FDate key, boolean notifyPutListeners);

}
