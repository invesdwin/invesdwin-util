package de.invesdwin.util.collections.loadingcache.historical.generic.query;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.time.date.FDate;

@Immutable
public final class DisabledGenericHistoricalCacheQueryElementFilter<V> implements IGenericHistoricalCacheQueryElementFilter<V> {

    @SuppressWarnings("rawtypes")
    private static final DisabledGenericHistoricalCacheQueryElementFilter INSTANCE = new DisabledGenericHistoricalCacheQueryElementFilter<>();

    private DisabledGenericHistoricalCacheQueryElementFilter() {}

    @Override
    public boolean isValid(final FDate valueKey, final V value) {
        return true;
    }

    @Override
    public boolean isDisabled() {
        return true;
    }

    @SuppressWarnings("unchecked")
    public static <T> DisabledGenericHistoricalCacheQueryElementFilter<T> getInstance() {
        return INSTANCE;
    }

}
