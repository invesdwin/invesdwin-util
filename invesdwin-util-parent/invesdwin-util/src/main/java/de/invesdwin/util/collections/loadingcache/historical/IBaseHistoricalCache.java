package de.invesdwin.util.collections.loadingcache.historical;

import de.invesdwin.util.collections.loadingcache.historical.key.GenericHistoricalCacheAdjustKeyProviderAccessor;

import de.invesdwin.util.collections.loadingcache.historical.generic.key.IGenericHistoricalCacheAdjustKeyProvider;

import java.util.Set;
import java.util.concurrent.ExecutorService;

import de.invesdwin.norva.beanpath.spi.IUnwrap;
import de.invesdwin.util.collections.loadingcache.historical.key.IHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.listener.IHistoricalCacheIncreaseMaximumSizeListener;
import de.invesdwin.util.collections.loadingcache.historical.listener.IHistoricalCacheOnClearListener;
import de.invesdwin.util.collections.loadingcache.historical.listener.IHistoricalCachePutListener;
import de.invesdwin.util.time.date.FDate;

public interface IBaseHistoricalCache
        extends IHistoricalCacheIncreaseMaximumSizeListener, IHistoricalCachePutListener, IUnwrap {

    /**
     * Return false to get a faster implementation
     */
    boolean isThreadSafe();

    /**
     * Return true to trade per-entry memory and node allocation for lock-free concurrent reads when many threads hit
     * the same cache.
     */
    default boolean isHighConcurrency() {
        return false;
    }

    /**
     * Use a different type of query core that works faster with limited unstable recursive queries, but minimally
     * slower with normal queries.
     */
    void enableTrailingQueryCore();

    /**
     * Keys should be aligned when cache misses are especially expensive. E.g. for recursive queries.
     */
    void setAlignKeys(boolean alignKeys);

    boolean isAlignKeys();

    long getLastRefreshMillis();

    IHistoricalCacheAdjustKeyProvider getAdjustKeyProvider();

    default IGenericHistoricalCacheAdjustKeyProvider getGenericAdjustKeyProvider() {
        return GenericHistoricalCacheAdjustKeyProviderAccessor.toGeneric(getAdjustKeyProvider());
    }

    IBaseHistoricalCacheShiftKeyProvider getShiftKeyProvider();

    IBaseHistoricalCacheQuery query();

    boolean containsKey(FDate key);

    void clear();

    Set<IHistoricalCacheOnClearListener> getOnClearListeners();

    boolean registerOnClearListener(IHistoricalCacheOnClearListener l);

    boolean unregisterOnClearListener(IHistoricalCacheOnClearListener l);

    Set<IHistoricalCacheIncreaseMaximumSizeListener> getIncreaseMaximumSizeListeners();

    boolean registerIncreaseMaximumSizeListener(IHistoricalCacheIncreaseMaximumSizeListener l);

    boolean unregisterIncreaseMaximumSizeListener(IHistoricalCacheIncreaseMaximumSizeListener l);

    void preloadData(ExecutorService executor);

    int size();

}
