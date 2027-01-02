package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanEntry;
import de.invesdwin.util.time.date.FDate;

@Immutable
public final class DisabledBooleanHistoricalCacheQueryElementFilter
        implements IBooleanHistoricalCacheQueryElementFilter {

    public static final DisabledBooleanHistoricalCacheQueryElementFilter INSTANCE =
            new DisabledBooleanHistoricalCacheQueryElementFilter();

    private DisabledBooleanHistoricalCacheQueryElementFilter() {}

    public static DisabledBooleanHistoricalCacheQueryElementFilter getInstance() {
        return INSTANCE;
    }

    @Override
    public boolean isValid(final FDate valueKey, final IBooleanEntry entry) {
        return true;
    }

    @Override
    public boolean isDisabled() {
        return true;
    }

}
