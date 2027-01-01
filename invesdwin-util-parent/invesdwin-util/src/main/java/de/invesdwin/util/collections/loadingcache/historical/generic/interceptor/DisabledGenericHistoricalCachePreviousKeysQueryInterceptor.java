package de.invesdwin.util.collections.loadingcache.historical.generic.interceptor;

import javax.annotation.concurrent.Immutable;

@Immutable
public final class DisabledGenericHistoricalCachePreviousKeysQueryInterceptor
        extends GenericHistoricalCachePreviousKeysQueryInterceptorSupport {

    private static final DisabledGenericHistoricalCachePreviousKeysQueryInterceptor INSTANCE = new DisabledGenericHistoricalCachePreviousKeysQueryInterceptor();

    private DisabledGenericHistoricalCachePreviousKeysQueryInterceptor() {}

    public static DisabledGenericHistoricalCachePreviousKeysQueryInterceptor getInstance() {
        return INSTANCE;
    }

}
