package de.invesdwin.util.collections.loadingcache.historical.primitive.integers;

import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query.IIntegerHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.IFDateProvider;

public interface IIntegerHistoricalCache extends IBaseHistoricalCache {

    IIntegerHistoricalCachePutProvider getPutProvider();

    IIntegerHistoricalCacheExtractKeyProvider getExtractKeyProvider();

    FDate extractKey(IFDateProvider key, int value);

    IIntegerHistoricalCacheShiftKeyProvider getShiftKeyProvider();

    IIntegerHistoricalCacheQuery query();

    IIntegerHistoricalEntry getEntryIfPresentUnadjusted(FDate key);

    void remove(FDate key);

    IIntegerHistoricalEntry putEntry(FDate key, int value, boolean notifyPutListeners);

    IIntegerHistoricalEntry putLoadedNullEntry(FDate key, boolean notifyPutListeners);

}
