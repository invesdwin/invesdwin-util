package de.invesdwin.util.collections.loadingcache.historical.generic.interceptor;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.time.date.FDate;

@Immutable
public final class DisabledGenericHistoricalCacheSizeQueryInterceptor implements IGenericHistoricalCacheSizeQueryInterceptor {

    public static final DisabledGenericHistoricalCacheSizeQueryInterceptor INSTANCE = new DisabledGenericHistoricalCacheSizeQueryInterceptor();

    private DisabledGenericHistoricalCacheSizeQueryInterceptor() {}

    @Override
    public long size(final FDate from, final FDate to) {
        return Long.MIN_VALUE;
    }

}
