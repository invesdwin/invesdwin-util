package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans;

import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query.IBooleanHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.IFDateProvider;

public interface IBooleanHistoricalCache extends IBaseHistoricalCache {

    IBooleanHistoricalCachePutProvider getPutProvider();

    IBooleanHistoricalCacheExtractKeyProvider getExtractKeyProvider();

    FDate extractKey(IFDateProvider key, boolean value);

    IBooleanHistoricalCacheShiftKeyProvider getShiftKeyProvider();

    IBooleanHistoricalCacheQuery query();

    IBooleanEntry getEntryIfPresentUnadjusted(FDate key);

    void remove(FDate key);

    IBooleanEntry putEntry(FDate key, boolean value, boolean notifyPutListeners);

    IBooleanEntry putMissingEntry(FDate key, boolean notifyPutListeners);

}
