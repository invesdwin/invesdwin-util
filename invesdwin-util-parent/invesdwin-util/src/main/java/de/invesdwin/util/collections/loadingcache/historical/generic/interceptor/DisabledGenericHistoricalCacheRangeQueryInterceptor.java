package de.invesdwin.util.collections.loadingcache.historical.generic.interceptor;

import javax.annotation.concurrent.Immutable;

@Immutable
public final class DisabledGenericHistoricalCacheRangeQueryInterceptor<V>
        extends GenericHistoricalCacheRangeQueryInterceptorSupport<V> {

    @SuppressWarnings("rawtypes")
    private static final DisabledGenericHistoricalCacheRangeQueryInterceptor INSTANCE = new DisabledGenericHistoricalCacheRangeQueryInterceptor<>();

    private DisabledGenericHistoricalCacheRangeQueryInterceptor() {}

    @SuppressWarnings("unchecked")
    public static <T> DisabledGenericHistoricalCacheRangeQueryInterceptor<T> getInstance() {
        return INSTANCE;
    }

}
