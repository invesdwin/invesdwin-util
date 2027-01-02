package de.invesdwin.util.collections.loadingcache.historical;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.loadingcache.historical.generic.AGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.IGenericHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheInternalMethods;
import de.invesdwin.util.time.date.FDate;

@Immutable
public final class TypedHistoricalCacheAdjustKeyProvider implements IGenericHistoricalCacheAdjustKeyProvider {

    public static final TypedHistoricalCacheAdjustKeyProvider INSTANCE = new TypedHistoricalCacheAdjustKeyProvider();

    private TypedHistoricalCacheAdjustKeyProvider() {}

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
    public boolean registerHistoricalCache(final AGenericHistoricalCache<?> historicalCache) {
        return true;
    }

    @Override
    public AGenericHistoricalCache<?> getParent() {
        return null;
    }

    @Override
    public <T> IGenericHistoricalCacheQuery<T> newQuery(final IGenericHistoricalCacheInternalMethods<T> internalMethodsArg) {
        throw new UnsupportedOperationException("Typed cache queries use typed cores");
    }

    @Override
    public boolean isAlreadyAdjustingKey() {
        return false;
    }

}
