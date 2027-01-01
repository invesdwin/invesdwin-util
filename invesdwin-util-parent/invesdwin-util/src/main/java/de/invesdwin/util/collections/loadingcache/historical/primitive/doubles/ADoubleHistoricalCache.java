package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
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
import de.invesdwin.util.collections.loadingcache.map.ConcurrentObject2ObjectMapLoadingCache;
import de.invesdwin.util.collections.loadingcache.map.EvictionMapLoadingCache;
import de.invesdwin.util.collections.loadingcache.map.NoCachingLoadingCache;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.IHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.IHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.query.IHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.query.IHistoricalCacheQueryWithFuture;
import de.invesdwin.util.collections.loadingcache.historical.key.IHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.key.IHistoricalCacheShiftKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.listener.IHistoricalCacheIncreaseMaximumSizeListener;
import de.invesdwin.util.collections.loadingcache.historical.listener.IHistoricalCacheOnClearListener;
import de.invesdwin.util.collections.loadingcache.historical.listener.IHistoricalCachePutListener;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.DoubleHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.IDoubleHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.IDoubleHistoricalCacheQueryWithFuture;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.internal.DoubleDefaultHistoricalCacheQueryCore;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.internal.IDoubleHistoricalCacheQueryCore;
import de.invesdwin.util.collections.loadingcache.historical.refresh.HistoricalCacheRefreshManager;
import de.invesdwin.util.math.Integers;
import de.invesdwin.util.math.expression.lambda.IEvaluateDoubleNullableFDate;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDates;
import de.invesdwin.util.time.date.IFDateProvider;

@ThreadSafe
public abstract class ADoubleHistoricalCache implements IDoubleHistoricalCache {

    public static final Integer DISABLED_MAXIMUM_SIZE = 0;
    public static final Integer UNLIMITED_MAXIMUM_SIZE = null;
    public static final Integer DEFAULT_MAXIMUM_SIZE = 100;
    public static final int DEFAULT_MAXIMUM_SIZE_LIMIT = 10_000;
    public static final EvictionMode EVICTION_MODE = EvictionMode.LeastRecentlyAdded;
    public static final boolean DEFAULT_ALIGN_KEYS = false;

    private static final WeakReference[] WEAKREFERENCE_EMPTY_ARRAY = new WeakReference[0];

    protected final IDoubleHistoricalCacheInternalMethods internalMethods = new DoubleHistoricalCacheInternalMethods();
    private IDoubleHistoricalCacheQueryCore queryCore = newQueryCore();
    private IHistoricalCacheAdjustKeyProvider adjustKeyProvider = new InnerAdjustKeyProvider();
    private final Set<IHistoricalCacheOnClearListener> onClearListeners = newListenerSet();
    private final Set<IHistoricalCacheIncreaseMaximumSizeListener> increaseMaximumSizeListeners = newListenerSet();
    private final IDoubleHistoricalCachePutProvider putProvider = new InnerPutProvider();
    private boolean cachingEnabled = newCachingEnabled(getInitialMaximumSize());
    private volatile long lastRefreshMillis = HistoricalCacheRefreshManager.getLastRefresh().millisValue();
    private volatile Integer maximumSize = getInitialMaximumSize();
    private final Integer initialMaximumSize = maximumSize;
    private IDoubleHistoricalCacheShiftKeyProvider shiftKeyProvider = new InnerShiftKeyProvider();
    private IDoubleHistoricalCacheExtractKeyProvider extractKeyProvider = new InnerExtractKeyProvider();
    private IBaseHistoricalCache shiftKeyDelegate;
    private boolean shiftKeyDelegateAlsoExtractKey;
    private IDoubleHistoricalCacheRangeQueryInterceptor rangeQueryInterceptor;
    private IDoubleHistoricalCacheNextQueryInterceptor nextQueryInterceptor;
    private IDoubleHistoricalCacheSizeQueryInterceptor sizeQueryInterceptor;
    @GuardedBy("this only during initialization")
    private volatile IDoubleHistoricalValuesMap valuesMap = new LazyDoubleValuesMap();
    private boolean alignKeys = DEFAULT_ALIGN_KEYS;

    public ADoubleHistoricalCache() {}

    protected Integer getInitialMaximumSize() {
        return DEFAULT_MAXIMUM_SIZE;
    }

    @Override
    public boolean isThreadSafe() {
        return true;
    }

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
        this.maximumSize = maximumSize;
        for (final IHistoricalCacheIncreaseMaximumSizeListener l : increaseMaximumSizeListeners) {
            final Integer listenerMaximumSize = l.getMaximumSize();
            final int listenerMaximumSizeLimited = Integers.min(maximumSize, l.getMaximumSizeLimit());
            if (listenerMaximumSize == null || listenerMaximumSize < listenerMaximumSizeLimited) {
                l.increaseMaximumSize(maximumSize, reason);
            }
        }
    }

    @Override
    public void enableTrailingQueryCore() {
        //the typed trailing core is demand-gated after this slice; the default core keeps the same key semantics
    }

    protected IDoubleHistoricalCacheQueryCore newQueryCore() {
        return new DoubleDefaultHistoricalCacheQueryCore(internalMethods);
    }

    private <T> Set<T> newListenerSet() {
        final ConcurrentMap<T, Boolean> map = Caffeine.newBuilder().weakKeys().<T, Boolean> build().asMap();
        return Collections.newSetFromMap(map);
    }

    protected void setAdjustKeyProvider(final IHistoricalCacheAdjustKeyProvider adjustKeyProvider) {
        this.adjustKeyProvider = adjustKeyProvider;
    }

    protected void setShiftKeyDelegate(final IBaseHistoricalCache shiftKeyDelegate, final boolean alsoExtractKey) {
        this.shiftKeyDelegate = shiftKeyDelegate;
        this.shiftKeyDelegateAlsoExtractKey = alsoExtractKey;
        shiftKeyProvider = new InnerShiftKeyProvider();
        if (alsoExtractKey) {
            extractKeyProvider = new InnerExtractKeyProvider();
        }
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

    protected abstract IEvaluateDoubleNullableFDate newLoadValue();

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
                return ADoubleHistoricalCache.this.isHighConcurrency();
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
                    return new ConcurrentObject2ObjectMapLoadingCache<FDate, T>(loadValue);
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
                return ADoubleHistoricalCache.this.getMaximumSizeLimit();
            }

            @Override
            public boolean isCachingEnabled() {
                return ADoubleHistoricalCache.this.isCachingEnabled();
            }
        });
        return loadingCache;
    }

    protected final IDoubleHistoricalCacheRangeQueryInterceptor getRangeQueryInterceptor() {
        if (rangeQueryInterceptor == null) {
            rangeQueryInterceptor = newRangeQueryInterceptor();
        }
        return rangeQueryInterceptor;
    }

    protected IDoubleHistoricalCacheRangeQueryInterceptor newRangeQueryInterceptor() {
        return null;
    }

    protected final IDoubleHistoricalCacheNextQueryInterceptor getNextQueryInterceptor() {
        if (nextQueryInterceptor == null) {
            nextQueryInterceptor = newNextQueryInterceptor();
        }
        return nextQueryInterceptor;
    }

    protected IDoubleHistoricalCacheNextQueryInterceptor newNextQueryInterceptor() {
        return null;
    }

    protected final IDoubleHistoricalCacheSizeQueryInterceptor getSizeQueryInterceptor() {
        if (sizeQueryInterceptor == null) {
            sizeQueryInterceptor = newSizeQueryInterceptor();
        }
        return sizeQueryInterceptor;
    }

    protected IDoubleHistoricalCacheSizeQueryInterceptor newSizeQueryInterceptor() {
        return null;
    }

    @Override
    public FDate extractKey(final IFDateProvider key, final double value) {
        if (shiftKeyDelegate != null && shiftKeyDelegateAlsoExtractKey
                && shiftKeyDelegate instanceof IHistoricalCache) {
            return extractDelegateKey(key, value);
        }
        if (key == null) {
            return adjustKeyProvider.newAlreadyAdjustedKey(extractKeyProvider.extractKey(null, value));
        }
        return adjustKeyProvider.newAlreadyAdjustedKey(key.asFDate());
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private FDate extractDelegateKey(final IFDateProvider key, final double value) {
        if (key == null) {
            return null;
        }
        final IHistoricalCache<Object> rawDelegate = (IHistoricalCache<Object>) shiftKeyDelegate;
        final FDate requestKey = key.asFDate();
        final FDate adjKey = rawDelegate.getAdjustKeyProvider().newAlreadyAdjustedKey(requestKey);
        final IHistoricalCacheQueryWithFuture<Object> delegateQuery = rawDelegate.query().setFutureEnabled();
        final IHistoricalEntry<Object> shiftEntry = delegateQuery.getEntry(adjKey);
        FDate extractedKey;
        if (shiftEntry != null) {
            extractedKey = shiftEntry.getKey();
        } else {
            return adjKey;
        }
        if (extractedKey.equalsNotNullSafe(requestKey)) {
            extractedKey = requestKey;
        }
        return adjustKeyProvider.newAlreadyAdjustedKey(extractedKey);
    }

    protected FDate innerExtractKey(final double value) {
        throw new UnsupportedOperationException(getClass().getSimpleName());
    }

    protected final FDate calculatePreviousKey(final FDate key) {
        if (key == null) {
            throw new IllegalArgumentException("key should not be null!");
        }
        return shiftKeyProvider.calculatePreviousKey(key);
    }

    protected final FDate calculateNextKey(final FDate key) {
        if (key == null) {
            throw new IllegalArgumentException("key should not be null!");
        }
        return shiftKeyProvider.calculateNextKey(key);
    }

    @Override
    public IDoubleHistoricalCacheShiftKeyProvider getShiftKeyProvider() {
        return shiftKeyProvider;
    }

    @Override
    public IHistoricalCacheAdjustKeyProvider getAdjustKeyProvider() {
        return adjustKeyProvider;
    }

    @Override
    public IDoubleHistoricalCacheExtractKeyProvider getExtractKeyProvider() {
        return extractKeyProvider;
    }

    protected FDate innerCalculatePreviousKey(final FDate key) {
        throw new UnsupportedOperationException(getClass().getSimpleName());
    }

    protected FDate innerCalculateNextKey(final FDate key) {
        throw new UnsupportedOperationException(getClass().getSimpleName());
    }

    @Override
    public IDoubleHistoricalCacheQuery query() {
        return new DoubleHistoricalCacheQuery(internalMethods);
    }

    @Override
    public boolean containsKey(final FDate key) {
        return getValuesMap().containsKey(key);
    }

    @Override
    public IDoubleHistoricalEntry getEntryIfPresentUnadjusted(final FDate key) {
        return getValuesMap().getIfPresent(key);
    }

    @Override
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
            final Integer currentMaximumSize = getMaximumSize();
            if (currentMaximumSize != null) {
                l.increaseMaximumSize(currentMaximumSize, "setShiftKeyDelegate");
            }
            final Integer listenerMaximumSize = l.getMaximumSize();
            if (listenerMaximumSize != null) {
                increaseMaximumSize(listenerMaximumSize, "setShiftKeyDelegate");
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean unregisterIncreaseMaximumSizeListener(final IHistoricalCacheIncreaseMaximumSizeListener l) {
        return increaseMaximumSizeListeners.remove(l);
    }

    protected IDoubleHistoricalValuesMap getValuesMap() {
        return valuesMap;
    }

    protected IDoubleHistoricalCachePutProvider getPutProviderInternal() {
        return putProvider;
    }

    @Override
    public IDoubleHistoricalCachePutProvider getPutProvider() {
        return putProvider;
    }

    @Override
    public IDoubleHistoricalEntry putEntry(final FDate key, final double value, final boolean notifyPutListeners) {
        if (!cachingEnabled) {
            return null;
        }
        final IDoubleHistoricalEntry entry = shiftKeyProvider.put(key, value);
        if (notifyPutListeners) {
            putProvider.put(key, entry, null, true);
        }
        return entry;
    }

    @Override
    public IDoubleHistoricalEntry putLoadedNullEntry(final FDate key, final boolean notifyPutListeners) {
        if (!cachingEnabled) {
            return null;
        }
        final IDoubleHistoricalEntry entry = shiftKeyProvider.maybeWrapLoadedNull(key);
        shiftKeyProvider.put(key, entry);
        if (notifyPutListeners) {
            putProvider.put(key, entry, null, true);
        }
        return entry;
    }

    protected IDoubleHistoricalValuesMap newValuesMap() {
        return new DoubleValuesMap();
    }

    @Override
    public void putPreviousKey(final FDate previousKey, final FDate valueKey) {
        queryCore.putPreviousKey(previousKey, valueKey);
    }

    @Override
    public void preloadData(final ExecutorService executor) {
        executor.execute(() -> {
            final IDoubleHistoricalCacheQueryWithFuture query = query().setFutureEnabled();
            query.getValue(FDates.MAX_DATE);
            query.getValue(FDates.MIN_DATE);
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
        }
        return null;
    }

    private final class LazyDoubleValuesMap extends DelegateLoadingCache<FDate, IDoubleHistoricalEntry>
            implements IDoubleHistoricalValuesMap {

        private LazyDoubleValuesMap() {
            super(null);
        }

        @Override
        protected IDoubleHistoricalValuesMap getDelegate() {
            if (valuesMap == this) {
                synchronized (ADoubleHistoricalCache.this) {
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
        public void putDirectly(final FDate key, final IDoubleHistoricalEntry value) {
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

    public class DoubleValuesMap extends ADelegateLoadingCache<FDate, IDoubleHistoricalEntry>
            implements IDoubleHistoricalValuesMap {

        @Override
        public IDoubleHistoricalEntry get(final FDate key) {
            invokeRefreshIfRequested();
            return super.get(key);
        }

        protected IDoubleHistoricalEntry superGet(final FDate key) {
            return super.get(key);
        }

        @Override
        protected ILoadingCache<FDate, IDoubleHistoricalEntry> newDelegate() {
            final Integer size = initialMaximumSize;
            final boolean threadSafe = isThreadSafe();
            final IEvaluateDoubleNullableFDate loadValueF = internalMethods.newLoadValue();
            return newLoadingCacheProvider(key -> {
                try {
                    final Double loaded = loadValueF.evaluateDoubleNullable(key);
                    if (loaded == null) {
                        return shiftKeyProvider.maybeWrapLoadedNull(key);
                    }
                    return shiftKeyProvider.maybeWrap(key, loaded.doubleValue());
                } catch (final Throwable t) {
                    throw new RuntimeException("At: " + ADoubleHistoricalCache.this.toString(), t);
                }
            }, size, threadSafe);
        }

        @Override
        public void put(final FDate key, final IDoubleHistoricalEntry value) {
            shiftKeyProvider.put(key, value);
        }

        @Override
        public void putDirectly(final FDate key, final IDoubleHistoricalEntry value) {
            super.put(key, value);
        }
    }

    private final class DoubleHistoricalCacheInternalMethods implements IDoubleHistoricalCacheInternalMethods {

        private final int parentIdentityHashCode = System.identityHashCode(ADoubleHistoricalCache.this);
        private IEvaluateDoubleNullableFDate loadValueF;
        private IEvaluateGenericFDate<IDoubleHistoricalEntry> computeEntryF;

        @Override
        public IDoubleHistoricalCacheQueryCore getQueryCore() {
            return queryCore;
        }

        @Override
        public IDoubleHistoricalCacheShiftKeyProvider getShiftKeyProvider() {
            return ADoubleHistoricalCache.this.getShiftKeyProvider();
        }

        @Override
        public IDoubleHistoricalCachePutProvider getPutProvider() {
            return putProvider;
        }

        @Override
        public IDoubleHistoricalValuesMap getValuesMap() {
            return ADoubleHistoricalCache.this.getValuesMap();
        }

        @Override
        public IDoubleHistoricalCacheRangeQueryInterceptor getRangeQueryInterceptor() {
            return ADoubleHistoricalCache.this.getRangeQueryInterceptor();
        }

        @Override
        public IDoubleHistoricalCacheNextQueryInterceptor getNextQueryInterceptor() {
            return ADoubleHistoricalCache.this.getNextQueryInterceptor();
        }

        @Override
        public IDoubleHistoricalCacheSizeQueryInterceptor getSizeQueryInterceptor() {
            return ADoubleHistoricalCache.this.getSizeQueryInterceptor();
        }

        @Override
        public IEvaluateDoubleNullableFDate newLoadValue() {
            if (loadValueF == null) {
                loadValueF = ADoubleHistoricalCache.this.newLoadValue();
            }
            return loadValueF;
        }

        @Override
        public IEvaluateGenericFDate<IDoubleHistoricalEntry> newComputeEntry() {
            if (computeEntryF == null) {
                final IEvaluateDoubleNullableFDate loadValue = newLoadValue();
                computeEntryF = key -> {
                    final Double loaded = loadValue.evaluateDoubleNullable(key);
                    if (loaded == null) {
                        return ImmutableDoubleHistoricalEntry.ofLoadedNull(key);
                    }
                    return ImmutableDoubleHistoricalEntry.of(key, loaded.doubleValue());
                };
            }
            return computeEntryF;
        }

        @Override
        public FDate calculatePreviousKey(final FDate key) {
            return ADoubleHistoricalCache.this.calculatePreviousKey(key);
        }

        @Override
        public FDate calculateNextKey(final FDate key) {
            return ADoubleHistoricalCache.this.calculateNextKey(key);
        }

        @Override
        public FDate innerCalculatePreviousKey(final FDate key) {
            return ADoubleHistoricalCache.this.innerCalculatePreviousKey(key);
        }

        @Override
        public FDate innerCalculateNextKey(final FDate key) {
            return ADoubleHistoricalCache.this.innerCalculateNextKey(key);
        }

        @Override
        public FDate adjustKey(final FDate key) {
            return ADoubleHistoricalCache.this.adjustKey(key);
        }

        @Override
        public FDate getHighestAllowedKey(final boolean update) {
            return ADoubleHistoricalCache.this.getHighestAllowedKey(update);
        }

        @Override
        public boolean isAdjustedKey(final FDate key) {
            return ADoubleHistoricalCache.this.isAdjustedKey(key);
        }

        @Override
        public FDate extractKey(final FDate key, final double value) {
            return ADoubleHistoricalCache.this.extractKey(key, value);
        }

        @Override
        public void remove(final FDate key) {
            ADoubleHistoricalCache.this.remove(key);
        }

        @Override
        public void putDirectly(final FDate key, final IDoubleHistoricalEntry value) {
            getValuesMap().putDirectly(key, value);
        }

        @Override
        public void invokeRefreshIfRequested() {
            ADoubleHistoricalCache.this.invokeRefreshIfRequested();
        }

        @Override
        public boolean isThreadSafe() {
            return ADoubleHistoricalCache.this.isThreadSafe();
        }

        @Override
        public boolean isHighConcurrency() {
            return ADoubleHistoricalCache.this.isHighConcurrency();
        }

        @Override
        public Integer getMaximumSize() {
            return ADoubleHistoricalCache.this.getMaximumSize();
        }

        @Override
        public void increaseMaximumSize(final int maximumSize, final String reason) {
            ADoubleHistoricalCache.this.increaseMaximumSize(maximumSize, reason);
        }

        @Override
        public IHistoricalCacheAdjustKeyProvider getAdjustKeyProvider() {
            return ADoubleHistoricalCache.this.adjustKeyProvider;
        }

        @Override
        public boolean isAlignKeys() {
            return ADoubleHistoricalCache.this.isAlignKeys();
        }

        @Override
        public int getParentIdentityHashCode() {
            return parentIdentityHashCode;
        }

        @Override
        public ADoubleHistoricalCache getParent() {
            return ADoubleHistoricalCache.this;
        }

        @Override
        public String toString() {
            return ADoubleHistoricalCache.this.toString();
        }

    }

    private final class InnerExtractKeyProvider implements IDoubleHistoricalCacheExtractKeyProvider {

        @Override
        public FDate extractKey(final IFDateProvider key, final double value) {
            if (key == null) {
                return innerExtractKey(value);
            }
            return key.asFDate();
        }

    }

    private final class InnerShiftKeyProvider implements IDoubleHistoricalCacheShiftKeyProvider {

        private final Function<FDate, IDoubleHistoricalEntry> computeEmpty =
                t -> new IndexedDoubleHistoricalEntry(internalMethods, t);

        private void putOrderedPair(final FDate previousKey, final double previousValue, final FDate nextKey,
                final double nextValue) {
            final IndexedDoubleHistoricalEntry previousEntry =
                    (IndexedDoubleHistoricalEntry) getValuesMap().computeIfAbsent(previousKey, computeEmpty);
            final IndexedDoubleHistoricalEntry nextEntry =
                    (IndexedDoubleHistoricalEntry) getValuesMap().computeIfAbsent(nextKey, computeEmpty);
            previousEntry.setValue(internalMethods, previousKey, previousValue);
            previousEntry.setNextKey(internalMethods, nextKey);
            nextEntry.setValue(internalMethods, nextKey, nextValue);
            nextEntry.setPrevKey(internalMethods, previousKey);
        }

        @SuppressWarnings({ "unchecked", "rawtypes" })
        @Override
        public FDate calculatePreviousKey(final FDate key) {
            if (shiftKeyDelegate != null && shiftKeyDelegate instanceof IHistoricalCache) {
                final IHistoricalCache rawDelegate = (IHistoricalCache) shiftKeyDelegate;
                final IHistoricalCacheShiftKeyProvider delegateShift = rawDelegate.getShiftKeyProvider();
                final FDate prevKey = delegateShift.calculatePreviousKey(key);
                return rawDelegate.getAdjustKeyProvider().newAlreadyAdjustedKey(prevKey);
            }
            final IndexedDoubleHistoricalEntry entry =
                    (IndexedDoubleHistoricalEntry) getValuesMap().computeIfAbsent(key, computeEmpty);
            return entry.getPrevKey(internalMethods);
        }

        @SuppressWarnings({ "unchecked", "rawtypes" })
        @Override
        public FDate calculateNextKey(final FDate key) {
            if (shiftKeyDelegate != null && shiftKeyDelegate instanceof IHistoricalCache) {
                final IHistoricalCache rawDelegate = (IHistoricalCache) shiftKeyDelegate;
                final IHistoricalCacheShiftKeyProvider delegateShift = rawDelegate.getShiftKeyProvider();
                final FDate nextKey = delegateShift.calculateNextKey(key);
                return rawDelegate.getAdjustKeyProvider().newAlreadyAdjustedKey(nextKey);
            }
            final IndexedDoubleHistoricalEntry entry =
                    (IndexedDoubleHistoricalEntry) getValuesMap().computeIfAbsent(key, computeEmpty);
            return entry.getNextKey(internalMethods);
        }

        @Override
        public void clear() {}

        @Override
        public IBaseHistoricalCache getParent() {
            if (shiftKeyDelegate != null) {
                return shiftKeyDelegate;
            }
            return ADoubleHistoricalCache.this;
        }

        @SuppressWarnings({ "unchecked", "rawtypes" })
        @Override
        public IBaseHistoricalCacheQuery newKeysQueryInterceptor() {
            if (shiftKeyDelegate != null && shiftKeyDelegate instanceof IHistoricalCache) {
                final IHistoricalCache rawDelegate = (IHistoricalCache) shiftKeyDelegate;
                if (rawDelegate.getShiftKeyProvider().hasKeysQueryInterceptor()) {
                    return (IBaseHistoricalCacheQuery) rawDelegate.query().setFutureEnabled();
                }
            }
            return null;
        }

        @SuppressWarnings({ "unchecked", "rawtypes" })
        @Override
        public boolean hasKeysQueryInterceptor() {
            if (shiftKeyDelegate != null && shiftKeyDelegate instanceof IHistoricalCache) {
                final IHistoricalCache rawDelegate = (IHistoricalCache) shiftKeyDelegate;
                return rawDelegate.getShiftKeyProvider().hasKeysQueryInterceptor();
            }
            return false;
        }

        @Override
        public IDoubleHistoricalEntry maybeWrap(final FDate key, final double value) {
            if (shiftKeyDelegate != null && shiftKeyDelegateAlsoExtractKey) {
                final FDate extractedKey = ADoubleHistoricalCache.this.extractKey(key, value);
                return IndexedDoubleHistoricalEntry.maybeExtractKey(internalMethods, extractedKey, value);
            }
            return IndexedDoubleHistoricalEntry.maybeExtractKey(internalMethods, key, value);
        }

        @Override
        public IDoubleHistoricalEntry maybeWrap(final FDate key, final IDoubleHistoricalEntry value) {
            if (shiftKeyDelegate != null) {
                return value;
            }
            return IndexedDoubleHistoricalEntry.maybeExtractKey(internalMethods, key, value);
        }

        @Override
        public IDoubleHistoricalEntry maybeWrapLoadedNull(final FDate key) {
            return IndexedDoubleHistoricalEntry.loadedNull(internalMethods, key);
        }

        @Override
        public IDoubleHistoricalEntry putEmpty(final FDate previousKey, final FDate valueKey,
                final IDoubleHistoricalEntry shiftKeyValueEntry, final FDate nextKey) {
            final IndexedDoubleHistoricalEntry entry;
            if (shiftKeyValueEntry instanceof IndexedDoubleHistoricalEntry) {
                entry = (IndexedDoubleHistoricalEntry) shiftKeyValueEntry;
            } else {
                entry = (IndexedDoubleHistoricalEntry) getValuesMap().computeIfAbsent(valueKey, computeEmpty);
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
        public IDoubleHistoricalEntry put(final FDate previousKey, final FDate valueKey, final double value,
                final IDoubleHistoricalEntry shiftKeyValueEntry, final FDate nextKey) {
            final IndexedDoubleHistoricalEntry entry;
            if (shiftKeyValueEntry instanceof IndexedDoubleHistoricalEntry) {
                entry = (IndexedDoubleHistoricalEntry) shiftKeyValueEntry;
            } else {
                entry = (IndexedDoubleHistoricalEntry) getValuesMap().computeIfAbsent(valueKey, computeEmpty);
            }
            entry.setValue(internalMethods, valueKey, value);
            if (previousKey != null) {
                entry.setPrevKey(internalMethods, previousKey);
            }
            if (nextKey != null) {
                entry.setNextKey(internalMethods, nextKey);
            }
            return entry;
        }

        @Override
        public IDoubleHistoricalEntry put(final FDate key, final IDoubleHistoricalEntry value) {
            final IndexedDoubleHistoricalEntry entry =
                    (IndexedDoubleHistoricalEntry) getValuesMap().computeIfAbsent(key, computeEmpty);
            if (value != null && value.isValuePresent()) {
                entry.setValue(internalMethods, key, value.getDoubleValue());
            } else {
                entry.setLoadedNull(internalMethods, key);
            }
            return entry;
        }

        @Override
        public IDoubleHistoricalEntry put(final FDate key, final double value) {
            final FDate extractedKey = shiftKeyDelegate != null && shiftKeyDelegateAlsoExtractKey
                    ? ADoubleHistoricalCache.this.extractKey(key, value)
                    : key;
            final IndexedDoubleHistoricalEntry entry =
                    (IndexedDoubleHistoricalEntry) getValuesMap().computeIfAbsent(extractedKey, computeEmpty);
            entry.setValue(internalMethods, extractedKey, value);
            return entry;
        }

    }

    private final class InnerPutProvider implements IDoubleHistoricalCachePutProvider {

        private final Set<IHistoricalCachePutListener> putListeners = newListenerSet();
        @SuppressWarnings("rawtypes")
        private final ASynchronizedFastIterableDelegateList<WeakReference> putListenersFast =
                new ASynchronizedFastIterableDelegateList<WeakReference>() {
                    @Override
                    protected List<WeakReference> newDelegate() {
                        return new ArrayList<>();
                    }
                };

        @Override
        public void put(final FDate newKey, final double newValue, final FDate prevKey, final double prevValue,
                final boolean notifyPutListeners) {
            put(newKey, new IndexedDoubleHistoricalEntry(internalMethods, newKey, newValue),
                    prevKey == null ? null : new IndexedDoubleHistoricalEntry(internalMethods, prevKey, prevValue),
                    notifyPutListeners);
        }

        @Override
        public void put(final FDate key, final IDoubleHistoricalEntry newEntry, final IDoubleHistoricalEntry prevEntry,
                final boolean notifyPutListeners) {
            if (!cachingEnabled || newEntry == null || !newEntry.isValuePresent()) {
                return;
            }
            shiftKeyProvider.put(key, newEntry);
            if (prevEntry != null && prevEntry.isValuePresent()) {
                shiftKeyProvider.put(prevEntry.getKey(), prevEntry.getDoubleValue());
            }
            if (notifyPutListeners && prevEntry != null) {
                notifyPutPrevious(prevEntry.getKey(), newEntry.getDoubleValue(), key);
            }
        }

        @Override
        public void put(final double newValue, final boolean notifyPutListeners) {
            if (!cachingEnabled) {
                return;
            }
            final FDate newKey = extractKey(null, newValue);
            shiftKeyProvider.put(newKey, newValue);
        }

        private void notifyPutPrevious(final FDate previousKey, final double value, final FDate valueKey) {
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

        @Override
        public Set<IHistoricalCachePutListener> getPutListeners() {
            return Collections.unmodifiableSet(putListeners);
        }

        @Override
        public boolean registerPutListener(final IHistoricalCachePutListener l) {
            if (l == ADoubleHistoricalCache.this) {
                return false;
            }
            if (putListeners.add(l)) {
                putListenersFast.add(new WeakReference<IHistoricalCachePutListener>(l));
                return true;
            }
            return false;
        }

        @SuppressWarnings("rawtypes")
        @Override
        public boolean unregisterPutListener(final IHistoricalCachePutListener l) {
            if (putListeners.remove(l)) {
                final WeakReference[] array = putListenersFast.asArray(WEAKREFERENCE_EMPTY_ARRAY);
                for (int i = 0; i < array.length; i++) {
                    if (array[i].get() == l) {
                        putListenersFast.remove(i);
                    }
                }
                return true;
            }
            return false;
        }

    }

    private final class InnerAdjustKeyProvider implements IHistoricalCacheAdjustKeyProvider {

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
        public boolean registerHistoricalCache(
                final de.invesdwin.util.collections.loadingcache.historical.AHistoricalCache<?> historicalCache) {
            return true;
        }

        @Override
        public de.invesdwin.util.collections.loadingcache.historical.AHistoricalCache<?> getParent() {
            return null;
        }

        @Override
        public <T> de.invesdwin.util.collections.loadingcache.historical.query.IHistoricalCacheQuery<T> newQuery(
                final de.invesdwin.util.collections.loadingcache.historical.query.internal.IHistoricalCacheInternalMethods<T> internalMethodsArg) {
            throw new UnsupportedOperationException("Typed cache queries use typed cores");
        }

        @Override
        public boolean isAlreadyAdjustingKey() {
            return false;
        }

    }

}
