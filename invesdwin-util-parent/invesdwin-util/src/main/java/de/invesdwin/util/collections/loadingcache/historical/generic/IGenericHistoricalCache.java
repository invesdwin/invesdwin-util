package de.invesdwin.util.collections.loadingcache.historical.generic;

import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.IGenericHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.IGenericHistoricalCachePutProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.IGenericHistoricalCacheShiftKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.IGenericHistoricalCacheExtractKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.IFDateProvider;

public interface IGenericHistoricalCache<V> extends IBaseHistoricalCache {

    @Override
    IGenericHistoricalCacheAdjustKeyProvider getAdjustKeyProvider();

    IGenericHistoricalCachePutProvider<V> getPutProvider();

    IGenericHistoricalCacheExtractKeyProvider<V> getExtractKeyProvider();

    /**
     * Should return the key if the value does not contain a key itself. The time should be the end time for bars.
     */
    FDate extractKey(IFDateProvider key, V value);

    IGenericHistoricalCacheShiftKeyProvider<V> getShiftKeyProvider();

    /**
     * Does not allow values from future per default.
     */
    IGenericHistoricalEntry<V> getEntryIfPresentUnadjusted(FDate key);

    IGenericHistoricalCacheQuery<V> query();

}
