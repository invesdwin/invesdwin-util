package de.invesdwin.util.collections.loadingcache.historical.generic.interceptor;

import java.util.Optional;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.time.date.FDate;

@Immutable
public class GenericHistoricalCacheNextQueryInterceptorSupport<V> implements IGenericHistoricalCacheNextQueryInterceptor<V> {

    @Override
    public Optional<? extends IGenericHistoricalEntry<V>> getNextEntry(final FDate key, final int shiftForwardUnits) {
        return null;
    }

    @Override
    public ICloseableIterable<? extends IGenericHistoricalEntry<V>> getNextEntries(final FDate key,
            final int shiftForwardUnits) {
        return null;
    }

}
