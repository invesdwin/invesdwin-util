package de.invesdwin.util.collections.loadingcache.historical.generic;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map.Entry;
import java.util.Set;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ExecutorService;
import java.util.function.Function;

import javax.annotation.concurrent.GuardedBy;
import javax.annotation.concurrent.ThreadSafe;

import com.github.benmanes.caffeine.cache.Caffeine;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.Collections;
import de.invesdwin.util.collections.eviction.EvictionMode;
import de.invesdwin.util.collections.eviction.IEvictionMap;
import de.invesdwin.util.collections.fast.concurrent.ASynchronizedFastIterableDelegateList;
import de.invesdwin.util.collections.loadingcache.ADelegateLoadingCache;
import de.invesdwin.util.collections.loadingcache.ALoadingCache;
import de.invesdwin.util.collections.loadingcache.DelegateLoadingCache;
import de.invesdwin.util.collections.loadingcache.ILoadingCache;
import de.invesdwin.util.collections.loadingcache.map.ConcurrentMapLoadingCache;
import de.invesdwin.util.collections.loadingcache.map.EvictionMapLoadingCache;
import de.invesdwin.util.collections.loadingcache.map.NoCachingLoadingCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.interceptor.DisabledGenericHistoricalCacheNextQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.generic.interceptor.DisabledGenericHistoricalCachePreviousKeysQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.generic.interceptor.DisabledGenericHistoricalCacheRangeQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.generic.interceptor.DisabledGenericHistoricalCacheSizeQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.generic.interceptor.IGenericHistoricalCacheNextQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.generic.interceptor.IGenericHistoricalCachePreviousKeysQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.generic.interceptor.IGenericHistoricalCacheRangeQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.generic.interceptor.IGenericHistoricalCacheSizeQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.generic.interceptor.RangeGenericHistoricalCacheNextQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.generic.interceptor.RangeGenericHistoricalCacheSizeQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.APullingGenericHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.IGenericHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.IGenericHistoricalCachePutProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.IGenericHistoricalCacheShiftKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.internal.DelegateGenericHistoricalCacheExtractKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.internal.DelegateGenericHistoricalCachePutProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.internal.DelegateGenericHistoricalCacheShiftKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.internal.IGenericHistoricalCacheExtractKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.listener.IHistoricalCacheIncreaseMaximumSizeListener;
import de.invesdwin.util.collections.loadingcache.historical.listener.IHistoricalCacheOnClearListener;
import de.invesdwin.util.collections.loadingcache.historical.listener.IHistoricalCachePutListener;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryWithFuture;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.index.IndexedFDate;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.GenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.AFilteringDelegateGenericHistoricalCacheQueryCore;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.CachedGenericHistoricalCacheQueryCore;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.IGenericHistoricalCacheQueryCore;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.TrailingGenericHistoricalCacheQueryCore;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.filter.FilteringGenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.refresh.HistoricalCacheRefreshManager;
import de.invesdwin.util.lang.string.description.TextDescription;
import de.invesdwin.util.math.Integers;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDates;
import de.invesdwin.util.time.date.IFDateProvider;

@ThreadSafe
public abstract class AGenericHistoricalCache<V> implements IGenericHistoricalCache<V> {

    public static final Integer DISABLED_MAXIMUM_SIZE = 0;
    public static final Integer UNLIMITED_MAXIMUM_SIZE = null;
    /**
     * 10k is normally sufficient for daily bars of stocks and also fast enough for intraday ticks to load.
     */
    public static final Integer DEFAULT_MAXIMUM_SIZE = 100;
    public static final int DEFAULT_MAXIMUM_SIZE_LIMIT = 10_000;
    public static final EvictionMode EVICTION_MODE = EvictionMode.LeastRecentlyAdded;
    public static final boolean DEFAULT_ALIGN_KEYS = false;

    private static final WeakReference[] WEAKREFERENCE_EMPTY_ARRAY = new WeakReference[0];
    private static final org.apache.logging.log4j.Logger LOG = org.apache.logging.log4j.LogManager
            .getLogger(AGenericHistoricalCache.class);
    private static boolean debugAutomaticReoptimization = false;

    protected final IGenericHistoricalCacheInternalMethods<V> internalMethods = new HistoricalCacheInternalMethods();

    private IGenericHistoricalCacheQueryCore<V> queryCore = newQueryCore();
    private final AFilteringDelegateGenericHistoricalCacheQueryCore<V> filteringQueryCore = new AFilteringDelegateGenericHistoricalCacheQueryCore<V>() {
        @Override
        protected IGenericHistoricalCacheQueryCore<V> getDelegate() {
            return queryCore;
        }
    };
    private IGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider = new InnerHistoricalCacheAdjustKeyProvider();
    private final Set<IHistoricalCacheOnClearListener> onClearListeners = newListenerSet();
    private final Set<IHistoricalCacheIncreaseMaximumSizeListener> increaseMaximumSizeListeners = newListenerSet();

    private IGenericHistoricalCachePutProvider<V> putProvider = new InnerHistoricalCachePutProvider();
    //must NOT read getMaximumSize() here: the maximumSize field initializer runs after this one (declaration order),
    //so getMaximumSize() would still be null at this point and newCachingEnabled(null) would always enable caching -
    //even for caches that start out at DISABLED_MAXIMUM_SIZE (0 means no caching); initialise from the same
    //getInitialMaximumSize() hook that the maximumSize field below is set from
    private boolean cachingEnabled = newCachingEnabled(getInitialMaximumSize());

    private volatile long lastRefreshMillis = HistoricalCacheRefreshManager.getLastRefresh().millisValue();
    private volatile Integer maximumSize = getInitialMaximumSize();
    /*
     * need to remember this, so that valuesMap lazy initialization uses the correct impl, since actual maximumSize
     * might increase afterwards before lazy init
     */
    private final Integer initialMaximumSize = maximumSize;
    private IGenericHistoricalCacheShiftKeyProvider<V> shiftKeyProvider = new InnerHistoricalCacheShiftKeyProvider();
    private IGenericHistoricalCacheExtractKeyProvider<V> extractKeyProvider = new InnerHistoricalCacheExtractKeyProvider();
    @GuardedBy("this only during initialization")
    private volatile IGenericHistoricalValuesMap<V> valuesMap = new LazyValuesMap();
    private boolean alignKeys = DEFAULT_ALIGN_KEYS;
    @GuardedBy("none for performance")
    private IGenericHistoricalCacheRangeQueryInterceptor<V> rangeQueryInterceptor;
    @GuardedBy("none for performance")
    private IGenericHistoricalCachePreviousKeysQueryInterceptor previousKeysQueryInterceptor;
    @GuardedBy("none for performance")
    private IGenericHistoricalCacheNextQueryInterceptor<V> nextQueryInterceptor;
    @GuardedBy("none for performance")
    private IGenericHistoricalCacheSizeQueryInterceptor sizeQueryInterceptor;

    public AGenericHistoricalCache() {}

    /**
     * You can enable this setting to get useful info when the automatic reoptimization happens, so you can hardcode the
     * optimal values for getMaximumSize() and getReadBackStepMillis() for this cache in these circumstances.
     */
    public static void setDebugAutomaticReoptimization(final boolean debugAutomaticReoptimization) {
        AGenericHistoricalCache.debugAutomaticReoptimization = debugAutomaticReoptimization;
    }

    public static boolean isDebugAutomaticReoptimization() {
        return debugAutomaticReoptimization;
    }

    /**
     * null means unlimited and 0 means no caching at all.
     */
    protected Integer getInitialMaximumSize() {
        return DEFAULT_MAXIMUM_SIZE;
    }

    /**
     * Return false to get a faster implementation
     */
    @Override
    public boolean isThreadSafe() {
        return true;
    }

    /**
     * Return true to select the lock-free ConcurrentHashMap backing for many concurrent readers at the cost of
     * per-entry node memory and allocation. Default false keeps the synchronized compact array backing.
     */
    @Override
    public boolean isHighConcurrency() {
        return false;
    }

    @Override
    public final Integer getMaximumSize() {
        return maximumSize;
    }

    @Override
    public boolean isCachingEnabled() {
        return cachingEnabled;
    }

    public static boolean newCachingEnabled(final Integer maximumSize) {
        return maximumSize == null || maximumSize != 0;
    }

    @Override
    public final void increaseMaximumSize(final int maximumSize, final String reason) {
        final Integer existingMaximumSize = this.maximumSize;
        final int usedMaximumSize = Integers.min(getMaximumSizeLimit(), maximumSize);
        if (existingMaximumSize == null || existingMaximumSize < usedMaximumSize) {
            innerIncreaseMaximumSize(usedMaximumSize, reason);
        }
    }

    @Override
    public int getMaximumSizeLimit() {
        return DEFAULT_MAXIMUM_SIZE_LIMIT;
    }

    protected void innerIncreaseMaximumSize(final int maximumSize, final String reason) {
        queryCore.increaseMaximumSize(maximumSize);
        if (isDebugAutomaticReoptimization() || maximumSize >= getMaximumSizeLimit()) {
            if (getMaximumSize() != null && getMaximumSize() > 0 && LOG.isDebugEnabled()) {
                LOG.debug(this + ": Increasing maximum size from [" + this.maximumSize + "] to [" + maximumSize
                        + "] with reason [" + reason + "]");
            }
        }
        this.maximumSize = maximumSize;
        for (final IHistoricalCacheIncreaseMaximumSizeListener l : increaseMaximumSizeListeners) {
            final Integer listenerMaximumSize = l.getMaximumSize();
            final int listenerMaximumSizeLimited = Integers.min(maximumSize, l.getMaximumSizeLimit());
            if (listenerMaximumSize == null || listenerMaximumSize.intValue() < listenerMaximumSizeLimited) {
                l.increaseMaximumSize(maximumSize, reason);
            }
        }
    }

    /**
     * Use a different type of query core that works faster with limited unstable recursive queries, but minimally
     * slower with normal queries.
     */
    @Override
    public void enableTrailingQueryCore() {
        if (!(queryCore instanceof TrailingGenericHistoricalCacheQueryCore)) {
            queryCore = new TrailingGenericHistoricalCacheQueryCore<>(internalMethods);
            if (getShiftKeyProvider().getParent() != this) {
                getShiftKeyProvider().getParent().enableTrailingQueryCore();
            }
        }
    }

    protected IGenericHistoricalCacheQueryCore<V> newQueryCore() {
        /*
         * always use lookback cache to make getPreviousXyz faster even though this instance might not cache anything in
         * the values map
         */
        return new CachedGenericHistoricalCacheQueryCore<V>(internalMethods);
    }

    private <T> Set<T> newListenerSet() {
        final ConcurrentMap<T, Boolean> map = Caffeine.newBuilder().weakKeys().<T, Boolean> build().asMap();
        return Collections.newSetFromMap(map);
    }

    protected void setAdjustKeyProvider(final IGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider) {
        Assertions.assertThat(this.adjustKeyProvider)
                .as("%s can only be set once", IGenericHistoricalCacheAdjustKeyProvider.class.getSimpleName())
                .isInstanceOf(InnerHistoricalCacheAdjustKeyProvider.class);
        Assertions.assertThat(adjustKeyProvider.registerHistoricalCache(this)).isTrue(); //need to first register, then set provider or else we might clear the provider too often
        this.adjustKeyProvider = adjustKeyProvider;
    }

    protected void setShiftKeyDelegate(final IGenericHistoricalCache<?> shiftKeyDelegate, final boolean alsoExtractKey) {
        if (isSetShiftKeyDelegateNeeded(shiftKeyDelegate)) {
            Assertions.assertThat(shiftKeyDelegate).as("Use null instead of this").isNotSameAs(this);
            Assertions.assertThat(this.shiftKeyProvider)
                    .as("%s can only be set once", IGenericHistoricalCacheShiftKeyProvider.class.getSimpleName())
                    .isInstanceOf(InnerHistoricalCacheShiftKeyProvider.class);
            this.shiftKeyProvider = DelegateGenericHistoricalCacheShiftKeyProvider.maybeWrap(internalMethods,
                    shiftKeyDelegate);
            //propagate the maximum size setting downwards without risking an endless recursion
            registerIncreaseMaximumSizeListener(shiftKeyDelegate);
            //and upwards
            shiftKeyDelegate.registerIncreaseMaximumSizeListener(this);
            cachingEnabled = shiftKeyDelegate.isCachingEnabled();
            if (alsoExtractKey && isSetExtractKeyDelegateNeeded(shiftKeyDelegate)) {
                this.extractKeyProvider = DelegateGenericHistoricalCacheExtractKeyProvider.maybeWrap(shiftKeyDelegate);
            }
        } else {
            final boolean alsoExtractKeyBefore = !isSetExtractKeyDelegateNeeded(shiftKeyDelegate);
            Assertions.assertThat(alsoExtractKey)
                    .as("Same shiftKeyDelegate was already set with alsoExtractKeyBefore=%s and now it is requested again with alsoExtractKey=%s",
                            alsoExtractKeyBefore, alsoExtractKey)
                    .isEqualTo(alsoExtractKeyBefore);
        }
    }

    private boolean isSetExtractKeyDelegateNeeded(final IGenericHistoricalCache<?> shiftKeyDelegate) {
        if (this.extractKeyProvider instanceof DelegateGenericHistoricalCacheExtractKeyProvider) {
            final DelegateGenericHistoricalCacheExtractKeyProvider<V> cShiftKeyProvider = (DelegateGenericHistoricalCacheExtractKeyProvider<V>) this.extractKeyProvider;
            if (cShiftKeyProvider.getDelegate() == shiftKeyDelegate) {
                return false;
            }
        }
        return true;
    }

    private boolean isSetShiftKeyDelegateNeeded(final IGenericHistoricalCache<?> shiftKeyDelegate) {
        if (this.shiftKeyProvider instanceof DelegateGenericHistoricalCacheShiftKeyProvider) {
            final DelegateGenericHistoricalCacheShiftKeyProvider<V> cShiftKeyProvider = (DelegateGenericHistoricalCacheShiftKeyProvider<V>) this.shiftKeyProvider;
            if (cShiftKeyProvider.getParent() == shiftKeyDelegate) {
                return false;
            }
        }
        return true;
    }

    protected void setPutDelegate(final AGenericHistoricalCache<? extends V> putDelegate) {
        Assertions.assertThat(putDelegate).as("Use null instead of this").isNotSameAs(this);
        setPutDelegate(putDelegate.getPutProvider());
    }

    @SuppressWarnings("unchecked")
    protected void setPutDelegate(final IGenericHistoricalCachePutProvider<? extends V> putProvider) {
        Assertions.assertThat(this.putProvider)
                .as("%s can only be set once", InnerHistoricalCachePutProvider.class.getSimpleName())
                .isInstanceOf(InnerHistoricalCachePutProvider.class);
        if (InnerHistoricalCachePutProvider.class.isAssignableFrom(putProvider.getClass())) {
            this.putProvider = DelegateGenericHistoricalCachePutProvider.maybeWrap(putProvider);
        } else {
            this.putProvider = (IGenericHistoricalCachePutProvider<V>) putProvider;
        }
    }

    @Override
    public final IGenericHistoricalCachePutProvider<V> getPutProvider() {
        return putProvider;
    }

    @Override
    public IGenericHistoricalCacheExtractKeyProvider<V> getExtractKeyProvider() {
        return extractKeyProvider;
    }

    protected FDate adjustKey(final FDate key) {
        return adjustKeyProvider.maybeAdjustKey(key);
    }

    protected FDate getHighestAllowedKey(final boolean update) {
        return adjustKeyProvider.getHighestAllowedKey(update);
    }

    protected boolean isAdjustedKey(final FDate key) {
        return adjustKeyProvider.isAdjustedKey(key);
    }

    /**
     * Keys should be aligned when cache misses are especially expensive. E.g. for recursive queries.
     */
    @Override
    public void setAlignKeys(final boolean alignKeys) {
        this.alignKeys = alignKeys;
    }

    @Override
    public boolean isAlignKeys() {
        return alignKeys;
    }

    @Override
    public long getLastRefreshMillis() {
        return lastRefreshMillis;
    }

    protected void invokeRefreshIfRequested() {
        final long lastRefreshMillisFromManager = HistoricalCacheRefreshManager.getLastRefreshMillis();
        if (lastRefreshMillis < lastRefreshMillisFromManager) {
            clear();
        }
    }

    protected abstract IEvaluateGenericFDate<V> newLoadValue();

    protected <T> ILoadingCache<FDate, T> newLoadingCacheProvider(final Function<FDate, T> loadValue,
            final Integer maximumSize, final boolean threadSafe) {
        final ALoadingCache<FDate, T> loadingCache = new ALoadingCache<FDate, T>() {

            @Override
            protected Integer getInitialMaximumSize() {
                return maximumSize;
            }

            @Override
            protected boolean isThreadSafe() {
                return threadSafe;
            }

            @Override
            protected boolean isHighConcurrency() {
                return AGenericHistoricalCache.this.isHighConcurrency();
            }

            @Override
            protected T loadValue(final FDate key) {
                return loadValue.apply(key);
            }

            @Override
            protected EvictionMode getEvictionMode() {
                return EVICTION_MODE;
            }

            @Override
            protected ILoadingCache<FDate, T> newConcurrentLoadingCache(final Function<FDate, T> loadValue,
                    final Integer maximumSize) {
                if (maximumSize == null) {
                    return new ConcurrentMapLoadingCache<FDate, T>(loadValue);
                }
                if (maximumSize == 0) {
                    return new NoCachingLoadingCache<FDate, T>(loadValue);
                }
                final IEvictionMap<FDate, T> evictionMap = getEvictionMode().newMap(maximumSize, true, true);
                Assertions.checkTrue(evictionMap.isThreadSafe(),
                        "Eviction mode does not support high concurrency: " + getEvictionMode());
                return new EvictionMapLoadingCache<FDate, T>(loadValue, evictionMap);
            }

        };
        increaseMaximumSizeListeners.add(new IHistoricalCacheIncreaseMaximumSizeListener() {
            @Override
            public void increaseMaximumSize(final int maximumSize, final String reason) {
                loadingCache.increaseMaximumSize(maximumSize);
            }

            @Override
            public Integer getMaximumSize() {
                return null;
            }

            @Override
            public int getMaximumSizeLimit() {
                return AGenericHistoricalCache.this.getMaximumSizeLimit();
            }

            @Override
            public boolean isCachingEnabled() {
                return AGenericHistoricalCache.this.isCachingEnabled();
            }
        });
        return loadingCache;
    }

    /**
     * Should return the key if the value does not contain a key itself. The time should be the end time for bars.
     */
    @Override
    public final FDate extractKey(final IFDateProvider key, final V value) {
        if (key == null) {
            final FDate extractedKey;
            if (value instanceof IGenericHistoricalEntry) {
                final IGenericHistoricalEntry<?> cValue = (IGenericHistoricalEntry<?>) value;
                extractedKey = cValue.getKey();
            } else if (value instanceof FDate) {
                extractedKey = (FDate) value;
            } else if (value instanceof IGenericHistoricalValue) {
                final IGenericHistoricalValue<?> cValue = (IGenericHistoricalValue<?>) value;
                extractedKey = cValue.asHistoricalEntry().getKey();
            } else {
                extractedKey = extractKeyProvider.extractKey(key, value);
            }
            return adjustKeyProvider.newAlreadyAdjustedKey(extractedKey);
        } else {
            final IndexedFDate indexedKey = IndexedFDate.maybeWrap(key, isThreadSafe());
            final FDate extractedKey = indexedKey.maybeExtractKey(extractKeyProvider, adjustKeyProvider, value, isThreadSafe());
            return extractedKey;
        }
    }

    /**
     * This is only for internal purposes, use extractKey instead.
     */
    protected FDate innerExtractKey(final V value) {
        throw new UnsupportedOperationException(getClass().getSimpleName());
    }

    protected final FDate calculatePreviousKey(final FDate key) {
        if (key == null) {
            throw new IllegalArgumentException("key should not be null!");
        }
        final FDate prevKey = shiftKeyProvider.calculatePreviousKey(key);
        return prevKey;
    }

    protected final FDate calculateNextKey(final FDate key) {
        if (key == null) {
            throw new IllegalArgumentException("key should not be null!");
        }
        final FDate nextKey = shiftKeyProvider.calculateNextKey(key);
        return nextKey;
    }

    @Override
    public IGenericHistoricalCacheShiftKeyProvider<V> getShiftKeyProvider() {
        return shiftKeyProvider;
    }

    @Override
    public IGenericHistoricalCacheAdjustKeyProvider getAdjustKeyProvider() {
        return adjustKeyProvider;
    }

    /**
     * This is only for internal purposes, use calculatePreviousKey instead.
     */
    protected FDate innerCalculatePreviousKey(final FDate key) {
        throw new UnsupportedOperationException(getClass().getSimpleName());
    }

    /**
     * This is only for internal purposes, use calculateNextKey instead.
     */
    protected FDate innerCalculateNextKey(final FDate key) {
        throw new UnsupportedOperationException(getClass().getSimpleName());
    }

    /**
     * Does not allow values from future per default.
     */
    @Override
    public final IGenericHistoricalCacheQuery<V> query() {
        return new FilteringGenericHistoricalCacheQuery<V>(internalMethods, adjustKeyProvider.newQuery(internalMethods));
    }

    @Override
    public boolean containsKey(final FDate key) {
        return getValuesMap().containsKey(key);
    }

    /**
     * Internal non-loading probe for a raw or already-adjusted key without align/adjust resolution.
     */
    public IGenericHistoricalEntry<V> getEntryIfPresentUnadjusted(final FDate key) {
        return getValuesMap().getIfPresent(key);
    }

    /**
     * For internal use only. Removal is only required in very special cases.
     */
    @Deprecated
    public void remove(final FDate key) {
        getValuesMap().remove(key);
    }

    @Override
    public void clear() {
        if (valuesMap != null) {
            if (!valuesMap.isEmpty()) {
                valuesMap.clear();
            }
        }
        //when clearing other caches they might become inconsistent...
        if (adjustKeyProvider.getParent() == this) {
            adjustKeyProvider.clear();
        }
        if (shiftKeyProvider.getParent() == this) {
            shiftKeyProvider.clear();
        }
        queryCore.clear();
        for (final IHistoricalCacheOnClearListener listener : onClearListeners) {
            listener.onClear();
        }
        lastRefreshMillis = HistoricalCacheRefreshManager.getLastRefreshMillis();
    }

    @Override
    public Set<IHistoricalCacheOnClearListener> getOnClearListeners() {
        return Collections.unmodifiableSet(onClearListeners);
    }

    @Override
    public boolean registerOnClearListener(final IHistoricalCacheOnClearListener l) {
        return onClearListeners.add(l);
    }

    @Override
    public boolean unregisterOnClearListener(final IHistoricalCacheOnClearListener l) {
        return onClearListeners.remove(l);
    }

    @Override
    public Set<IHistoricalCacheIncreaseMaximumSizeListener> getIncreaseMaximumSizeListeners() {
        return Collections.unmodifiableSet(increaseMaximumSizeListeners);
    }

    @Override
    public boolean registerIncreaseMaximumSizeListener(final IHistoricalCacheIncreaseMaximumSizeListener l) {
        if (l == this) {
            return false;
        }
        if (increaseMaximumSizeListeners.add(l)) {
            // propagate setting directly (does not cause an endless loop here)
            final Integer maximumSize = getMaximumSize();
            if (maximumSize != null) {
                l.increaseMaximumSize(maximumSize, "setShiftKeyDelegate");
            }
            final Integer listenerMaximumSize = l.getMaximumSize();
            if (listenerMaximumSize != null) {
                increaseMaximumSize(listenerMaximumSize, "setShiftKeyDelegate");
            }
            return true;
        } else {
            return false;
        }
    }

    @Override
    public boolean unregisterIncreaseMaximumSizeListener(final IHistoricalCacheIncreaseMaximumSizeListener l) {
        return increaseMaximumSizeListeners.remove(l);
    }

    protected final IGenericHistoricalCacheRangeQueryInterceptor<V> getRangeQueryInterceptor() {
        if (rangeQueryInterceptor == null) {
            rangeQueryInterceptor = newRangeQueryInterceptor();
        }
        return rangeQueryInterceptor;
    }

    protected IGenericHistoricalCacheRangeQueryInterceptor<V> newRangeQueryInterceptor() {
        return DisabledGenericHistoricalCacheRangeQueryInterceptor.getInstance();
    }

    protected final IGenericHistoricalCachePreviousKeysQueryInterceptor getPreviousKeysQueryInterceptor() {
        if (previousKeysQueryInterceptor == null) {
            previousKeysQueryInterceptor = newPreviousKeysQueryInterceptor();
        }
        return previousKeysQueryInterceptor;
    }

    protected IGenericHistoricalCachePreviousKeysQueryInterceptor newPreviousKeysQueryInterceptor() {
        return DisabledGenericHistoricalCachePreviousKeysQueryInterceptor.getInstance();
    }

    protected final IGenericHistoricalCacheNextQueryInterceptor<V> getNextQueryInterceptor() {
        if (nextQueryInterceptor == null) {
            nextQueryInterceptor = newNextQueryInterceptor();
        }
        return nextQueryInterceptor;
    }

    protected IGenericHistoricalCacheNextQueryInterceptor<V> newNextQueryInterceptor() {
        final IGenericHistoricalCacheRangeQueryInterceptor<V> rangeQueryInterceptor = getRangeQueryInterceptor();
        if (rangeQueryInterceptor instanceof DisabledGenericHistoricalCacheRangeQueryInterceptor) {
            return DisabledGenericHistoricalCacheNextQueryInterceptor.getInstance();
        } else {
            return new RangeGenericHistoricalCacheNextQueryInterceptor<V>(rangeQueryInterceptor);
        }
    }

    protected final IGenericHistoricalCacheSizeQueryInterceptor getSizeQueryInterceptor() {
        if (sizeQueryInterceptor == null) {
            sizeQueryInterceptor = newSizeQueryInterceptor();
        }
        return sizeQueryInterceptor;
    }

    protected IGenericHistoricalCacheSizeQueryInterceptor newSizeQueryInterceptor() {
        final IGenericHistoricalCacheRangeQueryInterceptor<V> rangeQueryInterceptor = getRangeQueryInterceptor();
        if (rangeQueryInterceptor instanceof DisabledGenericHistoricalCacheRangeQueryInterceptor) {
            return DisabledGenericHistoricalCacheSizeQueryInterceptor.INSTANCE;
        } else {
            return new RangeGenericHistoricalCacheSizeQueryInterceptor(this, rangeQueryInterceptor);
        }
    }

    protected IGenericHistoricalValuesMap<V> getValuesMap() {
        return valuesMap;
    }

    protected final FDate minKey() {
        return FDates.MIN_DATE;
    }

    protected final FDate maxKey() {
        return FDates.MAX_DATE;
    }

    private final class LazyValuesMap extends DelegateLoadingCache<FDate, IGenericHistoricalEntry<V>>
            implements IGenericHistoricalValuesMap<V> {

        private LazyValuesMap() {
            super(null);
        }

        @Override
        protected IGenericHistoricalValuesMap<V> getDelegate() {
            /*
             * initialize lazy, so that caches that are never used occupy less memory and so that newLoadValue is called
             * only after constructor
             */
            if (valuesMap == this) {
                synchronized (AGenericHistoricalCache.this) {
                    if (valuesMap == this) {
                        valuesMap = newValuesMap();
                        if (maximumSize != null && maximumSize != initialMaximumSize) {
                            innerIncreaseMaximumSize(maximumSize, "innerLoadCache lazy init");
                        }
                    }
                }
            }
            return valuesMap;
        }

        @Override
        public void putDirectly(final FDate key, final IGenericHistoricalEntry<V> value) {
            getDelegate().putDirectly(key, value);
        }

        @Override
        public boolean isEmpty() {
            if (valuesMap == this) {
                return true;
            }
            return super.isEmpty();
        }

        @Override
        public void clear() {
            if (valuesMap == this) {
                return;
            }
            super.clear();
        }
    }

    public class ValuesMap extends ADelegateLoadingCache<FDate, IGenericHistoricalEntry<V>> implements IGenericHistoricalValuesMap<V> {

        @Override
        public IGenericHistoricalEntry<V> get(final FDate key) {
            invokeRefreshIfRequested();
            return super.get(key);
        }

        protected IGenericHistoricalEntry<V> superGet(final FDate key) {
            return super.get(key);
        }

        @Override
        protected ILoadingCache<FDate, IGenericHistoricalEntry<V>> newDelegate() {
            final Integer size = initialMaximumSize;
            final boolean threadSafe = isThreadSafe();
            final IEvaluateGenericFDate<V> loadValueF = internalMethods.newLoadValue();
            return newLoadingCacheProvider(key -> {
                try {
                    final V value = loadValueF.evaluateGeneric(key);
                    return shiftKeyProvider.maybeWrap(key, value);
                } catch (final Throwable t) {
                    throw new RuntimeException("At: " + AGenericHistoricalCache.this.toString(), t);
                }
            }, size, threadSafe);
        }

        @Override
        public void put(final FDate key, final IGenericHistoricalEntry<V> value) {
            shiftKeyProvider.put(key, value);
        }

        @Override
        public void putDirectly(final FDate key, final IGenericHistoricalEntry<V> value) {
            super.put(key, value);
        }
    }

    private final class HistoricalCacheInternalMethods implements IGenericHistoricalCacheInternalMethods<V> {

        private final int parentIdentityHashCode = System.identityHashCode(AGenericHistoricalCache.this);
        private IEvaluateGenericFDate<V> loadValueF;
        private IEvaluateGenericFDate<IGenericHistoricalEntry<V>> computeEntryF;

        @Override
        public IGenericHistoricalCacheRangeQueryInterceptor<V> getRangeQueryInterceptor() {
            return AGenericHistoricalCache.this.getRangeQueryInterceptor();
        }

        @Override
        public IGenericHistoricalCachePreviousKeysQueryInterceptor getPreviousKeysQueryInterceptor() {
            return AGenericHistoricalCache.this.getPreviousKeysQueryInterceptor();
        }

        @Override
        public IGenericHistoricalCacheNextQueryInterceptor<V> getNextQueryInterceptor() {
            return AGenericHistoricalCache.this.getNextQueryInterceptor();
        }

        @Override
        public IGenericHistoricalCacheSizeQueryInterceptor getSizeQueryInterceptor() {
            return AGenericHistoricalCache.this.getSizeQueryInterceptor();
        }

        @Override
        public FDate calculatePreviousKey(final FDate key) {
            return AGenericHistoricalCache.this.calculatePreviousKey(key);
        }

        @Override
        public FDate calculateNextKey(final FDate key) {
            return AGenericHistoricalCache.this.calculateNextKey(key);
        }

        @Override
        public IGenericHistoricalValuesMap<V> getValuesMap() {
            return AGenericHistoricalCache.this.getValuesMap();
        }

        @Override
        public FDate adjustKey(final FDate key) {
            return AGenericHistoricalCache.this.adjustKey(key);
        }

        @Override
        public FDate getHighestAllowedKey(final boolean update) {
            return AGenericHistoricalCache.this.getHighestAllowedKey(update);
        }

        @Override
        public boolean isAdjustedKey(final FDate key) {
            return AGenericHistoricalCache.this.isAdjustedKey(key);
        }

        @Override
        public void remove(final FDate key) {
            AGenericHistoricalCache.this.remove(key);
        }

        @Override
        public FDate extractKey(final FDate key, final V value) {
            return AGenericHistoricalCache.this.extractKey(key, value);
        }

        @Override
        public Integer getMaximumSize() {
            return AGenericHistoricalCache.this.getMaximumSize();
        }

        @Override
        public boolean isThreadSafe() {
            return AGenericHistoricalCache.this.isThreadSafe();
        }

        @Override
        public boolean isHighConcurrency() {
            return AGenericHistoricalCache.this.isHighConcurrency();
        }

        @Override
        public void increaseMaximumSize(final int maximumSize, final String reason) {
            AGenericHistoricalCache.this.increaseMaximumSize(maximumSize, reason);
        }

        @Override
        public IGenericHistoricalCacheQuery<?> newKeysQueryInterceptor() {
            return AGenericHistoricalCache.this.getShiftKeyProvider().newKeysQueryInterceptor();
        }

        @Override
        public String toString() {
            return AGenericHistoricalCache.this.toString();
        }

        @Override
        public IEvaluateGenericFDate<IGenericHistoricalEntry<V>> newComputeEntry() {
            if (computeEntryF == null) {
                final IEvaluateGenericFDate<V> loadValueF = newLoadValue();
                computeEntryF = (key) -> {
                    final V value = loadValueF.evaluateGeneric(key);
                    return ImmutableGenericHistoricalEntry.maybeExtractKey(AGenericHistoricalCache.this, key, value);
                };
            }
            return computeEntryF;
        }

        @Override
        public IGenericHistoricalCachePutProvider<V> getPutProvider() {
            return AGenericHistoricalCache.this.getPutProvider();
        }

        @Override
        public IGenericHistoricalCacheQueryCore<V> getQueryCore() {
            return AGenericHistoricalCache.this.filteringQueryCore;
        }

        @Override
        public IEvaluateGenericFDate<V> newLoadValue() {
            if (loadValueF == null) {
                loadValueF = AGenericHistoricalCache.this.newLoadValue();
            }
            return loadValueF;
        }

        @Override
        public FDate innerCalculatePreviousKey(final FDate key) {
            return AGenericHistoricalCache.this.innerCalculatePreviousKey(key);
        }

        @Override
        public FDate innerCalculateNextKey(final FDate key) {
            return AGenericHistoricalCache.this.innerCalculateNextKey(key);
        }

        @Override
        public IGenericHistoricalCacheAdjustKeyProvider getAdjustKeyProvider() {
            return AGenericHistoricalCache.this.adjustKeyProvider;
        }

        @Override
        public void invokeRefreshIfRequested() {
            AGenericHistoricalCache.this.invokeRefreshIfRequested();
        }

        @Override
        public void putDirectly(final FDate key, final IGenericHistoricalEntry<V> value) {
            getValuesMap().putDirectly(key, value);
        }

        @Override
        public AGenericHistoricalCache<V> getParent() {
            return AGenericHistoricalCache.this;
        }

        @Override
        public boolean isAlignKeys() {
            return AGenericHistoricalCache.this.isAlignKeys();
        }

        @Override
        public int getParentIdentityHashCode() {
            return parentIdentityHashCode;
        }

    }

    private final class InnerHistoricalCacheExtractKeyProvider implements IGenericHistoricalCacheExtractKeyProvider<V> {

        private final int hashCode = super.hashCode();

        @Override
        public FDate extractKey(final IFDateProvider key, final V value) {
            final FDate innerExtractKey = innerExtractKey(value);
            final IndexedFDate indexed = IndexedFDate.maybeWrap(innerExtractKey, isThreadSafe());
            indexed.putExtractedKey(extractKeyProvider, adjustKeyProvider, isThreadSafe());
            return indexed;
        }

        @Override
        public int hashCode() {
            return hashCode;
        }

        @Override
        public boolean equals(final Object obj) {
            return obj.hashCode() == hashCode;
        }

    }

    private final class InnerHistoricalCacheShiftKeyProvider implements IGenericHistoricalCacheShiftKeyProvider<V> {

        private final Function<FDate, IGenericHistoricalEntry<V>> computeEmpty = new Function<FDate, IGenericHistoricalEntry<V>>() {
            @Override
            public IGenericHistoricalEntry<V> apply(final FDate t) {
                return new IndexedGenericHistoricalEntry<>(internalMethods, t);
            }
        };

        private void putOrderedPair(final FDate previousKey, final V previousValue, final FDate nextKey,
                final V nextValue) {
            final IndexedGenericHistoricalEntry<V> previousEntry = (IndexedGenericHistoricalEntry<V>) getValuesMap()
                    .computeIfAbsent(previousKey, computeEmpty);
            final IndexedGenericHistoricalEntry<V> nextEntry = (IndexedGenericHistoricalEntry<V>) getValuesMap()
                    .computeIfAbsent(nextKey, computeEmpty);
            previousEntry.setValue(internalMethods, previousKey, previousValue);
            previousEntry.setNextKey(internalMethods, nextKey);
            nextEntry.setValue(internalMethods, nextKey, nextValue);
            nextEntry.setPrevKey(internalMethods, previousKey);
        }

        @Override
        public FDate calculatePreviousKey(final FDate key) {
            final IndexedGenericHistoricalEntry<V> entry = (IndexedGenericHistoricalEntry<V>) getValuesMap().computeIfAbsent(key,
                    computeEmpty);
            return entry.getPrevKey(internalMethods);
        }

        @Override
        public FDate calculateNextKey(final FDate key) {
            final IndexedGenericHistoricalEntry<V> entry = (IndexedGenericHistoricalEntry<V>) getValuesMap().computeIfAbsent(key,
                    computeEmpty);
            return entry.getNextKey(internalMethods);
        }

        @Override
        public void clear() {}

        @Override
        public AGenericHistoricalCache<?> getParent() {
            return AGenericHistoricalCache.this;
        }

        @Override
        public IGenericHistoricalCacheQuery<?> newKeysQueryInterceptor() {
            return null;
        }

        @Override
        public boolean hasKeysQueryInterceptor() {
            return false;
        }

        @Override
        public IGenericHistoricalEntry<V> maybeWrap(final FDate key, final V value) {
            return IndexedGenericHistoricalEntry.maybeExtractKey(internalMethods, key, value);
        }

        @Override
        public IGenericHistoricalEntry<V> maybeWrap(final FDate key, final IGenericHistoricalEntry<V> value) {
            return IndexedGenericHistoricalEntry.maybeExtractKey(internalMethods, key, value);
        }

        @Override
        public IGenericHistoricalEntry<V> put(final FDate previousKey, final FDate valueKey, final V value,
                final IGenericHistoricalEntry<V> shiftKeyValueEntry, final FDate nextKey) {
            final IndexedGenericHistoricalEntry<V> entry;
            if (shiftKeyValueEntry != null) {
                //we can skip setting the value again here
                entry = (IndexedGenericHistoricalEntry<V>) shiftKeyValueEntry;
            } else {
                entry = (IndexedGenericHistoricalEntry<V>) getValuesMap().computeIfAbsent(valueKey, computeEmpty);
                if (value != null) {
                    entry.setValue(internalMethods, valueKey, value);
                }
            }
            if (previousKey != null) {
                entry.setPrevKey(internalMethods, previousKey);
            }
            if (nextKey != null) {
                entry.setNextKey(internalMethods, nextKey);
            }
            return entry;
        }

        @Override
        public IGenericHistoricalEntry<V> put(final FDate key, final IGenericHistoricalEntry<V> value) {
            final IndexedGenericHistoricalEntry<V> entry = (IndexedGenericHistoricalEntry<V>) getValuesMap().computeIfAbsent(key,
                    computeEmpty);
            final V valueIfPresent = value.getValueIfPresent();
            if (valueIfPresent != null) {
                entry.setValue(internalMethods, key, valueIfPresent);
            }
            return entry;
        }

        @Override
        public IGenericHistoricalEntry<V> put(final FDate key, final V value) {
            final IndexedGenericHistoricalEntry<V> entry = (IndexedGenericHistoricalEntry<V>) getValuesMap().computeIfAbsent(key,
                    computeEmpty);
            if (value != null) {
                entry.setValue(internalMethods, key, value);
            }
            return entry;
        }

    }

    private final class InnerHistoricalCacheAdjustKeyProvider implements IGenericHistoricalCacheAdjustKeyProvider {

        @Override
        public FDate adjustKey(final FDate key) {
            return key;
        }

        @Override
        public boolean isAdjustedKey(final FDate key) {
            return true;
        }

        @Override
        public FDate maybeAdjustKey(final FDate key) {
            return key;
        }

        @Override
        public FDate newAlreadyAdjustedKey(final FDate key) {
            return key;
        }

        @Override
        public void clear() {}

        @Override
        public FDate getHighestAllowedKey(final boolean forceUpdate) {
            return null;
        }

        @Override
        public FDate getPreviousHighestAllowedKey() {
            return null;
        }

        @Override
        public boolean registerHistoricalCache(final AGenericHistoricalCache<?> historicalCcache) {
            return true;
        }

        @Override
        public AGenericHistoricalCache<?> getParent() {
            return AGenericHistoricalCache.this;
        }

        @Override
        public <T> IGenericHistoricalCacheQuery<T> newQuery(final IGenericHistoricalCacheInternalMethods<T> internalMethods) {
            return new GenericHistoricalCacheQuery<T>(internalMethods);
        }

        @Override
        public boolean isAlreadyAdjustingKey() {
            return APullingGenericHistoricalCacheAdjustKeyProvider.isGlobalAlreadyAdjustingKey();
        }

    }

    private final class InnerHistoricalCachePutProvider implements IGenericHistoricalCachePutProvider<V> {

        private final Set<IHistoricalCachePutListener> putListeners = newListenerSet();
        @SuppressWarnings("rawtypes")
        private final ASynchronizedFastIterableDelegateList<WeakReference> putListenersFast = new ASynchronizedFastIterableDelegateList<WeakReference>() {
            @Override
            protected List<WeakReference> newDelegate() {
                return new ArrayList<>();
            }
        };

        @Override
        public void put(final FDate newKey, final V newValue, final FDate prevKey, final V prevValue,
                final boolean notifyPutListeners) {
            if (!cachingEnabled) {
                return;
            }
            if (newValue != null) {
                if (prevValue != null) {
                    putPrevAndNextPair(newKey, newValue, prevKey, prevValue, notifyPutListeners);
                } else {
                    putPrevAndNext(null, newKey, newValue, null, false);
                }
            }
        }

        @Override
        public void put(final V newValue, final V prevValue, final boolean notifyPutListeners) {
            if (!cachingEnabled) {
                return;
            }
            if (newValue != null) {
                final FDate newKey = extractKey(null, newValue);
                if (prevValue != null) {
                    final FDate prevKey = extractKey(null, prevValue);
                    putPrevAndNextPair(newKey, newValue, prevKey, prevValue, notifyPutListeners);
                } else {
                    putPrevAndNext(null, newKey, newValue, null, false);
                }
            }
        }

        @Override
        public void put(final Entry<FDate, V> newEntry, final Entry<FDate, V> prevEntry,
                final boolean notifyPutListeners) {
            if (!cachingEnabled) {
                return;
            }
            if (newEntry != null) {
                final V newValue = newEntry.getValue();
                if (newValue != null) {
                    final FDate newKey = newEntry.getKey();
                    if (prevEntry != null) {
                        final FDate prevKey = prevEntry.getKey();
                        final V prevValue = prevEntry.getValue();
                        putPrevAndNextPair(newKey, newValue, prevKey, prevValue, notifyPutListeners);
                    } else {
                        putPrevAndNext(null, newKey, newValue, null, false);
                    }
                }
            }
        }

        private void putPrevAndNextPair(final FDate newKey, final V newValue, final FDate prevKey, final V prevValue,
                final boolean notifyPutListeners) {
            final IGenericHistoricalCacheShiftKeyProvider<V> shiftProvider = shiftKeyProvider;
            if (shiftProvider != null && shiftProvider.getClass() == InnerHistoricalCacheShiftKeyProvider.class
                    && prevKey != null && newKey != null && prevKey.compareTo(newKey) < 0) {
                ((InnerHistoricalCacheShiftKeyProvider) shiftProvider).putOrderedPair(prevKey, prevValue, newKey,
                        newValue);
                if (notifyPutListeners) {
                    notifyPutPrevious(prevKey, newValue, newKey);
                }
            } else {
                putPrevAndNext(newKey, prevKey, prevValue, null, false);
                //notifyPutListeners only relevant for putPrevious
                putPrevAndNext(null, newKey, newValue, prevKey, notifyPutListeners);
            }
        }

        private void putPrevAndNext(final FDate nextKey, final FDate valueKey, final V value, final FDate previousKey,
                final boolean notifyPutListeners) {
            if (previousKey != null && nextKey != null) {
                if (!(previousKey.compareTo(nextKey) <= 0)) {
                    throw new IllegalArgumentException(TextDescription
                            .format("%s: previousKey [%s] <= nextKey [%s] not matched", this, previousKey, nextKey));
                }
            }
            IGenericHistoricalEntry<V> shiftKeyValueEntry = null;
            if (previousKey != null) {
                shiftKeyValueEntry = putPrevious(previousKey, value, valueKey, notifyPutListeners);
            }
            boolean updated = shiftKeyValueEntry != null;
            if (nextKey != null) {
                final boolean success = putNext(nextKey, value, valueKey, shiftKeyValueEntry);
                if (success) {
                    updated = true;
                }
            }
            if (!updated) {
                //set value only if not already done by putPrevious or putNext
                shiftKeyProvider.put(valueKey, value);
            }
        }

        @SuppressWarnings("rawtypes")
        private IGenericHistoricalEntry<V> putPrevious(final FDate previousKey, final V value, final FDate valueKey,
                final boolean notifyPutListeners) {
            final int compare = previousKey.compareTo(valueKey);
            if (!(compare <= 0)) {
                throw new IllegalArgumentException(TextDescription
                        .format("%s: previousKey [%s] <= value [%s] not matched", this, previousKey, valueKey));
            }
            if (compare != 0) {
                //from value to previous backward
                final IGenericHistoricalEntry<V> newShiftKeyValueEntry = shiftKeyProvider.put(previousKey, valueKey, value,
                        null, null);
                //from previous to value forward
                shiftKeyProvider.put(null, previousKey, null, null, valueKey);
                if (notifyPutListeners) {
                    notifyPutPrevious(previousKey, value, valueKey);
                }
                return newShiftKeyValueEntry;
            } else {
                return null;
            }
        }

        @SuppressWarnings("rawtypes")
        private void notifyPutPrevious(final FDate previousKey, final V value, final FDate valueKey) {
            queryCore.putPrevious(previousKey, value, valueKey);
            if (!putListenersFast.isEmpty()) {
                final WeakReference[] array = putListenersFast.asArray(WEAKREFERENCE_EMPTY_ARRAY);
                for (int i = 0, fastIndex = 0; i < array.length; i++, fastIndex++) {
                    final IHistoricalCachePutListener l = (IHistoricalCachePutListener) array[i].get();
                    if (l == null) {
                        putListenersFast.remove(fastIndex);
                        fastIndex--;
                    } else {
                        l.putPreviousKey(previousKey, valueKey);
                    }
                }
            }
        }

        private boolean putNext(final FDate nextKey, final V value, final FDate valueKey,
                final IGenericHistoricalEntry<V> shiftKeyValueEntry) {
            final int compare = nextKey.compareTo(valueKey);
            if (!(compare >= 0)) {
                throw new IllegalArgumentException(
                        TextDescription.format("%s: nextKey [%s] >= value [%s] not matched", this, nextKey, valueKey));
            }
            if (compare != 0) {
                //from value to next forward
                shiftKeyProvider.put(null, valueKey, value, shiftKeyValueEntry, nextKey);
                //from next to value backward
                shiftKeyProvider.put(valueKey, nextKey, null, null, null);
                return true;
            } else {
                return false;
            }
        }

        @Override
        public Set<IHistoricalCachePutListener> getPutListeners() {
            return Collections.unmodifiableSet(putListeners);
        }

        @Override
        public boolean registerPutListener(final IHistoricalCachePutListener l) {
            if (l == AGenericHistoricalCache.this) {
                return false;
            }
            if (putListeners.add(l)) {
                putListenersFast.add(new WeakReference<IHistoricalCachePutListener>(l));
                return true;
            } else {
                return false;
            }
        }

        @SuppressWarnings("rawtypes")
        @Override
        public boolean unregisterPutListener(final IHistoricalCachePutListener l) {
            if (putListeners.remove(l)) {
                final WeakReference[] array = putListenersFast.asArray(WEAKREFERENCE_EMPTY_ARRAY);
                for (int i = 0; i < array.length; i++) {
                    final IHistoricalCachePutListener existing = (IHistoricalCachePutListener) array[i].get();
                    if (existing == l) {
                        putListenersFast.remove(i);
                    }
                }
                return true;
            } else {
                return false;
            }
        }

    }

    @Override
    public void putPreviousKey(final FDate previousKey, final FDate valueKey) {
        queryCore.putPreviousKey(previousKey, valueKey);
    }

    protected IGenericHistoricalValuesMap<V> newValuesMap() {
        return new ValuesMap();
    }

    @Override
    public void preloadData(final ExecutorService executor) {
        executor.execute(new Runnable() {
            @Override
            public void run() {
                final IGenericHistoricalCacheQueryWithFuture<V> query = query().setFutureEnabled();
                query.getValue(FDates.MAX_DATE);
                query.getValue(FDates.MIN_DATE);
            }
        });
    }

    @Override
    public int size() {
        return valuesMap.size();
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> T unwrap(final Class<T> type) {
        if (type.isAssignableFrom(getClass())) {
            return (T) this;
        } else {
            return null;
        }
    }

}
