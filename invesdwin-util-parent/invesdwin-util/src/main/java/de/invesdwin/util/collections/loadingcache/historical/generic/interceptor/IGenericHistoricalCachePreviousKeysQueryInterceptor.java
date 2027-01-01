package de.invesdwin.util.collections.loadingcache.historical.generic.interceptor;

import java.util.Optional;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.time.date.FDate;

public interface IGenericHistoricalCachePreviousKeysQueryInterceptor {

    Optional<FDate> getPreviousKey(FDate key, int shiftBackUnits);

    ICloseableIterable<FDate> getPreviousKeys(FDate key, int shiftBackUnits);

}
