package de.invesdwin.util.collections.loadingcache.historical.generic.key;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.loadingcache.historical.generic.AGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.internal.ANonRecursivePullingGenericHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.internal.ARecursivePullingGenericHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;

@ThreadSafe
public abstract class APullingGenericHistoricalCacheAdjustKeyProvider implements IGenericHistoricalCacheAdjustKeyProvider {

    private final IGenericHistoricalCacheAdjustKeyProvider delegate;

    public APullingGenericHistoricalCacheAdjustKeyProvider(final AGenericHistoricalCache<?> parent) {
        if (isPullingRecursive()) {
            this.delegate = new ARecursivePullingGenericHistoricalCacheAdjustKeyProvider(parent) {
                @Override
                protected FDate innerGetHighestAllowedKey() {
                    return APullingGenericHistoricalCacheAdjustKeyProvider.this.innerGetHighestAllowedKey();
                }
            };
        } else {
            this.delegate = new ANonRecursivePullingGenericHistoricalCacheAdjustKeyProvider(parent) {
                @Override
                protected FDate innerGetHighestAllowedKey() {
                    return APullingGenericHistoricalCacheAdjustKeyProvider.this.innerGetHighestAllowedKey();
                }
            };
        }
    }

    protected abstract FDate innerGetHighestAllowedKey();

    protected abstract boolean isPullingRecursive();

    @Override
    public FDate adjustKey(final FDate key) {
        return delegate.adjustKey(key);
    }

    @Override
    public FDate maybeAdjustKey(final FDate key) {
        return delegate.maybeAdjustKey(key);
    }

    @Override
    public boolean isAdjustedKey(final FDate key) {
        return delegate.isAdjustedKey(key);
    }

    @Override
    public FDate newAlreadyAdjustedKey(final FDate key) {
        return delegate.newAlreadyAdjustedKey(key);
    }

    @Override
    public void clear() {
        delegate.clear();
    }

    @Override
    public FDate getHighestAllowedKey(final boolean update) {
        return delegate.getHighestAllowedKey(update);
    }

    @Override
    public FDate getPreviousHighestAllowedKey() {
        return delegate.getPreviousHighestAllowedKey();
    }

    @Override
    public boolean registerHistoricalCache(final AGenericHistoricalCache<?> historicalCache) {
        return delegate.registerHistoricalCache(historicalCache);
    }

    @Override
    public AGenericHistoricalCache<?> getParent() {
        return delegate.getParent();
    }

    @Override
    public <T> IGenericHistoricalCacheQuery<T> newQuery(
            final de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods<T> queryCore) {
        return delegate.newQuery(queryCore);
    }

    @Override
    public boolean isAlreadyAdjustingKey() {
        return delegate.isAlreadyAdjustingKey();
    }

    public static boolean isGlobalAlreadyAdjustingKey() {
        return ARecursivePullingGenericHistoricalCacheAdjustKeyProvider.isGlobalAlreadyAdjustingKey();
    }

    @Override
    public boolean equals(final Object obj) {
        return obj == this || delegate.equals(obj);
    }

    @Override
    public int hashCode() {
        return delegate.hashCode();
    }

}
