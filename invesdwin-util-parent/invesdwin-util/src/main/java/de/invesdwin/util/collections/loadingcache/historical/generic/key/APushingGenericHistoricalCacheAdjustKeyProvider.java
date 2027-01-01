package de.invesdwin.util.collections.loadingcache.historical.generic.key;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.collections.loadingcache.historical.generic.AGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.internal.ANonRecursivePullingGenericHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.internal.ARecursivePullingGenericHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.internal.GenericHistoricalCacheForClear;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;

@ThreadSafe
public abstract class APushingGenericHistoricalCacheAdjustKeyProvider implements IGenericHistoricalCacheAdjustKeyProvider {

    private volatile FDate curHighestAllowedKey;
    private volatile FDate prevHighestAllowedKey;
    private final Set<GenericHistoricalCacheForClear> historicalCachesForClear = ILockCollectionFactory.getInstance(true)
            .newSet();
    private final IGenericHistoricalCacheAdjustKeyProvider pullingAdjustKeyProvider;
    private final int hashCode = super.hashCode();

    public APushingGenericHistoricalCacheAdjustKeyProvider(final AGenericHistoricalCache<?> parent) {
        if (isPullingRecursive()) {
            this.pullingAdjustKeyProvider = new ARecursivePullingGenericHistoricalCacheAdjustKeyProvider(parent) {
                @Override
                protected FDate innerGetHighestAllowedKey() {
                    return getInitialHighestAllowedKey();
                }
            };
        } else {
            this.pullingAdjustKeyProvider = new ANonRecursivePullingGenericHistoricalCacheAdjustKeyProvider(parent) {

                @Override
                protected FDate innerGetHighestAllowedKey() {
                    return getInitialHighestAllowedKey();
                }

            };
        }
    }

    protected abstract boolean isPullingRecursive();

    @Override
    public boolean equals(final Object obj) {
        return obj == this;
    }

    @Override
    public int hashCode() {
        return hashCode;
    }

    @Override
    public AGenericHistoricalCache<?> getParent() {
        return pullingAdjustKeyProvider.getParent();
    }

    @Override
    public boolean isAlreadyAdjustingKey() {
        return pullingAdjustKeyProvider.isAlreadyAdjustingKey();
    }

    @Override
    public FDate adjustKey(final FDate key) {
        if (key == null) {
            return null;
        }
        final FDate highestAllowedKey = getHighestAllowedKey(true);
        if (key.isAfter(highestAllowedKey)) {
            return highestAllowedKey;
        } else {
            return key;
        }
    }

    protected abstract FDate getInitialHighestAllowedKey();

    public void pushHighestAllowedKey(final FDate highestAllowedKey) {
        final FDate curHighestAllowedKeyCopy = curHighestAllowedKey;
        if (curHighestAllowedKeyCopy == null && highestAllowedKey != null) {
            clear();
        }
        this.prevHighestAllowedKey = curHighestAllowedKeyCopy;
        this.curHighestAllowedKey = highestAllowedKey;
    }

    @Override
    public FDate getHighestAllowedKey(final boolean update) {
        final FDate curHighestAllowedKeyCopy = curHighestAllowedKey;
        if (curHighestAllowedKeyCopy != null) {
            //already pushed, so keep that
            return curHighestAllowedKeyCopy;
        }
        //keep pulling until first push
        return pullingAdjustKeyProvider.getHighestAllowedKey(update);
    }

    @Override
    public FDate getPreviousHighestAllowedKey() {
        final FDate prevHighestAllowedKeyCopy = prevHighestAllowedKey;
        if (prevHighestAllowedKeyCopy != null) {
            //already pushed, so keep that
            return prevHighestAllowedKeyCopy;
        }
        //keep pulling until first push
        return pullingAdjustKeyProvider.getPreviousHighestAllowedKey();
    }

    @Override
    public void clear() {
        //        curHighestAllowedKey = null; // dont clear highestallowedkey or else backtests might get confused
        if (!historicalCachesForClear.isEmpty()) {
            //make copy to prevent recusion
            final List<GenericHistoricalCacheForClear> historicalCachesForClearCopy = new ArrayList<GenericHistoricalCacheForClear>(
                    historicalCachesForClear);
            //remove references to prevent memory leaks
            historicalCachesForClear.clear();
            for (int elementIndex = 0; elementIndex < historicalCachesForClearCopy.size(); elementIndex++) {
                final GenericHistoricalCacheForClear c = historicalCachesForClearCopy.get(elementIndex);
                c.clear();
            }
            pullingAdjustKeyProvider.clear();
        }
    }

    @Override
    public boolean registerHistoricalCache(final AGenericHistoricalCache<?> historicalCache) {
        if (curHighestAllowedKey == null) {
            return historicalCachesForClear.add(new GenericHistoricalCacheForClear(historicalCache));
        } else {
            //clear now, since next access will be with a valid highest allowed key
            historicalCache.clear();
            return true;
        }
    }

    @Override
    public FDate newAlreadyAdjustedKey(final FDate key) {
        return AdjustedFDate.newAdjustedKey(this, key);
    }

    @Override
    public FDate maybeAdjustKey(final FDate key) {
        return AdjustedFDate.maybeAdjustKey(this, key);
    }

    @Override
    public boolean isAdjustedKey(final FDate key) {
        return AdjustedFDate.isAdjustedKey(this, key);
    }

    @Override
    public final <T> IGenericHistoricalCacheQuery<T> newQuery(
            final de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods<T> internalMethods) {
        return new de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.adjust.AdjustingGenericHistoricalCacheQuery<T>(
                internalMethods);
    }

}
