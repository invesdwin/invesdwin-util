package de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerHistoricalEntry;
import de.invesdwin.util.time.date.FDate;

@Immutable
public final class DisabledIntegerHistoricalCacheQueryElementFilter
        implements IIntegerHistoricalCacheQueryElementFilter {

    public static final DisabledIntegerHistoricalCacheQueryElementFilter INSTANCE =
            new DisabledIntegerHistoricalCacheQueryElementFilter();

    private DisabledIntegerHistoricalCacheQueryElementFilter() {}

    public static DisabledIntegerHistoricalCacheQueryElementFilter getInstance() {
        return INSTANCE;
    }

    @Override
    public boolean isValid(final FDate valueKey, final IIntegerHistoricalEntry entry) {
        return true;
    }

}
