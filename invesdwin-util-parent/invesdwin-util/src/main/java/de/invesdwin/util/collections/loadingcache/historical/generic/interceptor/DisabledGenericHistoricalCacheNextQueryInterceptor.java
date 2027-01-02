package de.invesdwin.util.collections.loadingcache.historical.generic.interceptor;

import javax.annotation.concurrent.Immutable;

@Immutable
public final class DisabledGenericHistoricalCacheNextQueryInterceptor<V>
        extends GenericHistoricalCacheNextQueryInterceptorSupport<V> {

    @SuppressWarnings("rawtypes")
    private static final DisabledGenericHistoricalCacheNextQueryInterceptor INSTANCE = new DisabledGenericHistoricalCacheNextQueryInterceptor<>();

    private DisabledGenericHistoricalCacheNextQueryInterceptor() {}

    @SuppressWarnings("unchecked")
    public static <T> DisabledGenericHistoricalCacheNextQueryInterceptor<T> getInstance() {
        return INSTANCE;
    }

}
