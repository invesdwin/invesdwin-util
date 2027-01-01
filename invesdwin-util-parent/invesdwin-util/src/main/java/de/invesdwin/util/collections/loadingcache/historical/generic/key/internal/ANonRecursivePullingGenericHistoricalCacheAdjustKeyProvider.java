package de.invesdwin.util.collections.loadingcache.historical.generic.key.internal;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.collections.loadingcache.historical.generic.AGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.AdjustedFDate;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.IGenericHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.concurrent.lock.ILock;
import de.invesdwin.util.time.date.FDate;

@ThreadSafe
public abstract class ANonRecursivePullingGenericHistoricalCacheAdjustKeyProvider
        implements IGenericHistoricalCacheAdjustKeyProvider {

    private volatile FDate curHighestAllowedKey;
    private volatile FDate prevHighestAllowedKey;
    private final Set<GenericHistoricalCacheForClear> historicalCachesForClear;
    private final AGenericHistoricalCache<?> parent;
    private final int hashCode = super.hashCode();
    private final ILock highestAllowedKeyLock;

    public ANonRecursivePullingGenericHistoricalCacheAdjustKeyProvider(final AGenericHistoricalCache<?> parent) {
        this.parent = parent;
        final ILockCollectionFactory lockFactory = ILockCollectionFactory.getInstance(parent.isThreadSafe(), parent.isHighConcurrency());
        this.historicalCachesForClear = lockFactory.newSet();
        this.highestAllowedKeyLock = lockFactory
                .newLock(getClass().getSimpleName() + "_highestAllowedKeyLock");
    }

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
        return parent;
    }

    @Override
    public FDate adjustKey(final FDate key) {
        if (key == null) {
            return null;
        }
        final FDate curHighestAllowedKeyCopy = curHighestAllowedKey;
        if (curHighestAllowedKeyCopy != null && key.isBeforeOrEqualTo(curHighestAllowedKeyCopy)) {
            return key;
        }
        final FDate currentHighestAllowedKey = getHighestAllowedKeyUpdateCached();
        if (currentHighestAllowedKey != null && key.isAfterNotNullSafe(currentHighestAllowedKey)) {
            return currentHighestAllowedKey;
        }
        return key;
    }

    private FDate getHighestAllowedKeyUpdateCached() {
        final FDate newHighestAllowedKey = innerGetHighestAllowedKey();
        if (newHighestAllowedKey == null) {
            return curHighestAllowedKey;
        }
        final List<GenericHistoricalCacheForClear> historicalCachesForClearCopy;
        highestAllowedKeyLock.lock();
        try {
            final FDate curHighestAllowedKeyCopy = curHighestAllowedKey;
            final boolean purge = curHighestAllowedKeyCopy == null;
            if (purge) {
                //purge maybe already remembered keys above curHighestAllowedKey
                historicalCachesForClearCopy = drainHistoricalCachesForClear();
            } else {
                historicalCachesForClearCopy = null;
            }
        } finally {
            highestAllowedKeyLock.unlock();
        }
        if (historicalCachesForClearCopy != null) {
            invokeHistoricalCacheClear(historicalCachesForClearCopy);
        }
        highestAllowedKeyLock.lock();
        try {
            final FDate curHighestAllowedKeyCopy = curHighestAllowedKey;
            if (curHighestAllowedKeyCopy == null || curHighestAllowedKeyCopy.isBeforeNotNullSafe(newHighestAllowedKey)) {
                prevHighestAllowedKey = curHighestAllowedKeyCopy;
                curHighestAllowedKey = newHighestAllowedKey;
            }
            return curHighestAllowedKey;
        } finally {
            highestAllowedKeyLock.unlock();
        }
    }

    @Override
    public FDate getHighestAllowedKey(final boolean update) {
        final FDate curHighestAllowedKeyCopy = curHighestAllowedKey;
        if (curHighestAllowedKeyCopy != null && !update) {
            return curHighestAllowedKeyCopy;
        }
        return getHighestAllowedKeyUpdateCached();
    }

    @Override
    public FDate getPreviousHighestAllowedKey() {
        return prevHighestAllowedKey;
    }

    protected abstract FDate innerGetHighestAllowedKey();

    @Override
    public void clear() {
        //        curHighestAllowedKey = null; // dont clear highestallowedkey or else backtests might get confused
        final List<GenericHistoricalCacheForClear> historicalCachesForClearCopy;
        highestAllowedKeyLock.lock();
        try {
            historicalCachesForClearCopy = drainHistoricalCachesForClear();
        } finally {
            highestAllowedKeyLock.unlock();
        }
        invokeHistoricalCacheClear(historicalCachesForClearCopy);
    }

    private List<GenericHistoricalCacheForClear> drainHistoricalCachesForClear() {
        if (historicalCachesForClear.isEmpty()) {
            return null;
        }
        //make copy to prevent recusion
        final List<GenericHistoricalCacheForClear> historicalCachesForClearCopy = new ArrayList<GenericHistoricalCacheForClear>(
                historicalCachesForClear);
        //remove references to prevent memory leaks
        historicalCachesForClear.clear();
        return historicalCachesForClearCopy;
    }

    private void invokeHistoricalCacheClear(final List<GenericHistoricalCacheForClear> historicalCachesForClearCopy) {
        if (historicalCachesForClearCopy == null) {
            return;
        }
        for (int elementIndex = 0; elementIndex < historicalCachesForClearCopy.size(); elementIndex++) {
            final GenericHistoricalCacheForClear c = historicalCachesForClearCopy.get(elementIndex);
            c.clear();
        }
    }

    @Override
    public boolean registerHistoricalCache(final AGenericHistoricalCache<?> historicalCache) {
        highestAllowedKeyLock.lock();
        try {
            if (curHighestAllowedKey == null) {
                return historicalCachesForClear.add(new GenericHistoricalCacheForClear(historicalCache));
            }
        } finally {
            highestAllowedKeyLock.unlock();
        }
        historicalCache.clear();
        return true;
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
    public boolean isAlreadyAdjustingKey() {
        return false;
    }

    @Override
    public final <T> IGenericHistoricalCacheQuery<T> newQuery(
            final de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods<T> internalMethods) {
        return new de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.adjust.AdjustingGenericHistoricalCacheQuery<T>(
                internalMethods);
    }

}
