package de.invesdwin.util.collections.loadingcache.historical.generic.key;

import de.invesdwin.util.collections.loadingcache.historical.generic.AGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.key.IHistoricalCacheAdjustKeyProvider;

public interface IGenericHistoricalCacheAdjustKeyProvider extends IHistoricalCacheAdjustKeyProvider {

    boolean registerHistoricalCache(AGenericHistoricalCache<?> historicalCache);

    AGenericHistoricalCache<?> getParent();

    <T> IGenericHistoricalCacheQuery<T> newQuery(IGenericHistoricalCacheInternalMethods<T> queryCore);

}
