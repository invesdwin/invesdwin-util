package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleEntry;
import de.invesdwin.util.time.date.FDate;

@Immutable
public final class DisabledDoubleHistoricalCacheQueryElementFilter
        implements IDoubleHistoricalCacheQueryElementFilter {

    public static final DisabledDoubleHistoricalCacheQueryElementFilter INSTANCE =
            new DisabledDoubleHistoricalCacheQueryElementFilter();

    private DisabledDoubleHistoricalCacheQueryElementFilter() {}

    public static DisabledDoubleHistoricalCacheQueryElementFilter getInstance() {
        return INSTANCE;
    }

    @Override
    public boolean isValid(final FDate valueKey, final IDoubleEntry entry) {
        return true;
    }

    @Override
    public boolean isDisabled() {
        return true;
    }

}
