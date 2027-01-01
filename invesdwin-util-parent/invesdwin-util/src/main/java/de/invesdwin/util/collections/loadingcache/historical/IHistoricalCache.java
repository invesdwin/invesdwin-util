package de.invesdwin.util.collections.loadingcache.historical;

import de.invesdwin.util.collections.loadingcache.historical.key.IHistoricalCachePutProvider;
import de.invesdwin.util.collections.loadingcache.historical.key.IHistoricalCacheShiftKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.key.internal.IHistoricalCacheExtractKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.query.IHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.IFDateProvider;

public interface IHistoricalCache<V> extends IBaseHistoricalCache {

    IHistoricalCachePutProvider<V> getPutProvider();

    IHistoricalCacheExtractKeyProvider<V> getExtractKeyProvider();

    /**
     * Should return the key if the value does not contain a key itself. The time should be the end time for bars.
     */
    FDate extractKey(IFDateProvider key, V value);

    IHistoricalCacheShiftKeyProvider<V> getShiftKeyProvider();

    /**
     * Does not allow values from future per default.
     */
    IHistoricalCacheQuery<V> query();

}
