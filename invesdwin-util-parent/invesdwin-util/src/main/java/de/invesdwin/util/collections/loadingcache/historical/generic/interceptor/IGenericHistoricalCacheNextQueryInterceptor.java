package de.invesdwin.util.collections.loadingcache.historical.generic.interceptor;

import java.util.Optional;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.time.date.FDate;

public interface IGenericHistoricalCacheNextQueryInterceptor<V> {

    Optional<? extends IGenericHistoricalEntry<V>> getNextEntry(FDate key, int shiftForwardUnits);

    ICloseableIterable<? extends IGenericHistoricalEntry<V>> getNextEntries(FDate key, int shiftForwardUnits);

}
