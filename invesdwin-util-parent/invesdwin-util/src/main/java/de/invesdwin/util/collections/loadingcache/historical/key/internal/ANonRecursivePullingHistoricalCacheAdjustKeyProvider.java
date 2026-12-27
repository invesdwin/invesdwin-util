package de.invesdwin.util.collections.loadingcache.historical.key.internal;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.collections.loadingcache.historical.AHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.key.AdjustedFDate;
import de.invesdwin.util.collections.loadingcache.historical.key.IHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.query.IHistoricalCacheQuery;
import de.invesdwin.util.concurrent.lock.ILock;
import de.invesdwin.util.time.date.FDate;

@ThreadSafe
public abstract class ANonRecursivePullingHistoricalCacheAdjustKeyProvider
        implements IHistoricalCacheAdjustKeyProvider {

    private volatile FDate curHighestAllowedKey;
    private volatile FDate prevHighestAllowedKey;
    private final Set<HistoricalCacheForClear> historicalCachesForClear;
    private final AHistoricalCache<?> parent;
    private final int hashCode = super.hashCode();
    private final ILock highestAllowedKeyLock;

    public ANonRecursivePullingHistoricalCacheAdjustKeyProvider(final AHistoricalCache<?> parent) {
        this.parent = parent;
        final ILockCollectionFactory lockFactory = ILockCollectionFactory.getInstance(parent.isThreadSafe());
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
    public AHistoricalCache<?> getParent() {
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
        highestAllowedKeyLock.lock();
        try {
            final FDate curHighestAllowedKeyCopy = curHighestAllowedKey;
            final boolean purge = curHighestAllowedKeyCopy == null;
            if (newHighestAllowedKey != null) {
                if (purge) {
                    //purge maybe already remembered keys above curHighestAllowedKey
                    clear();
                }
                if (purge || curHighestAllowedKeyCopy.isBeforeNotNullSafe(newHighestAllowedKey)) {
                    prevHighestAllowedKey = curHighestAllowedKeyCopy;
                    curHighestAllowedKey = newHighestAllowedKey;
                }
            }
            return curHighestAllowedKey;
        } finally {
            highestAllowedKeyLock.unlock();
        }
    }

    @Override
    public FDate getHighestAllowedKey(final boolean update) {
        highestAllowedKeyLock.lock();
        try {
            if (curHighestAllowedKey == null || update) {
                getHighestAllowedKeyUpdateCached();
            }
            return curHighestAllowedKey;
        } finally {
            highestAllowedKeyLock.unlock();
        }
    }

    @Override
    public FDate getPreviousHighestAllowedKey() {
        return prevHighestAllowedKey;
    }

    protected abstract FDate innerGetHighestAllowedKey();

    @Override
    public void clear() {
        //        curHighestAllowedKey = null; // dont clear highestallowedkey or else backtests might get confused
        final List<HistoricalCacheForClear> historicalCachesForClearCopy;
        highestAllowedKeyLock.lock();
        try {
            if (historicalCachesForClear.isEmpty()) {
                return;
            }
            //make copy to prevent recusion
            historicalCachesForClearCopy = new ArrayList<HistoricalCacheForClear>(historicalCachesForClear);
            //remove references to prevent memory leaks
            historicalCachesForClear.clear();
        } finally {
            highestAllowedKeyLock.unlock();
        }
        for (int elementIndex = 0; elementIndex < historicalCachesForClearCopy.size(); elementIndex++) {
            final HistoricalCacheForClear c = historicalCachesForClearCopy.get(elementIndex);
            c.clear();
        }
    }

    @Override
    public boolean registerHistoricalCache(final AHistoricalCache<?> historicalCache) {
        highestAllowedKeyLock.lock();
        try {
            if (curHighestAllowedKey == null) {
                return historicalCachesForClear.add(new HistoricalCacheForClear(historicalCache));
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
    public final <T> IHistoricalCacheQuery<T> newQuery(
            final de.invesdwin.util.collections.loadingcache.historical.query.internal.IHistoricalCacheInternalMethods<T> internalMethods) {
        return new de.invesdwin.util.collections.loadingcache.historical.query.internal.adjust.AdjustingHistoricalCacheQuery<T>(
                internalMethods);
    }

}
