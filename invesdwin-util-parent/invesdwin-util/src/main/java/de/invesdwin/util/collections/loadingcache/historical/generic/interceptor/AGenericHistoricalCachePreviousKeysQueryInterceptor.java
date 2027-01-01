package de.invesdwin.util.collections.loadingcache.historical.generic.interceptor;

import java.util.Optional;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;

@Immutable
public abstract class AGenericHistoricalCachePreviousKeysQueryInterceptor
        implements IGenericHistoricalCachePreviousKeysQueryInterceptor {

    private final IGenericHistoricalCacheQuery<?> parentQuery;

    public AGenericHistoricalCachePreviousKeysQueryInterceptor(final IGenericHistoricalCacheQuery<?> parentQuery) {
        this.parentQuery = parentQuery;
    }

    @Override
    public abstract Optional<FDate> getPreviousKey(FDate key, int shiftBackUnits);

    @Override
    public ICloseableIterable<FDate> getPreviousKeys(final FDate key, final int shiftBackUnits) {
        final Optional<FDate> optionalFromKey = getPreviousKey(key, shiftBackUnits);
        if (optionalFromKey == null) {
            return null;
        }
        final FDate fromKey = optionalFromKey.orElse(null);
        if (fromKey == null) {
            return null;
        }
        return parentQuery.getKeys(fromKey, key);
    }

}
