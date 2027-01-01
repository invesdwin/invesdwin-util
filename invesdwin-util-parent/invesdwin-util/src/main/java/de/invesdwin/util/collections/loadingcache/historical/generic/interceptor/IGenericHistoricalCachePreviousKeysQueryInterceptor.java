package de.invesdwin.util.collections.loadingcache.historical.generic.interceptor;

import java.util.Optional;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.time.date.FDate;

public interface IGenericHistoricalCachePreviousKeysQueryInterceptor {

    Optional<FDate> getPreviousKey(FDate key, int shiftBackUnits);

    IGenericIterable<FDate> getPreviousKeys(FDate key, int shiftBackUnits);

}
