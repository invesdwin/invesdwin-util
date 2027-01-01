package de.invesdwin.util.collections.loadingcache.historical.generic.interceptor;

import java.util.Optional;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.time.date.FDate;

@Immutable
public class GenericHistoricalCachePreviousKeysQueryInterceptorSupport
        implements IGenericHistoricalCachePreviousKeysQueryInterceptor {

    @Override
    public Optional<FDate> getPreviousKey(final FDate key, final int shiftBackUnits) {
        return null;
    }

    @Override
    public ICloseableIterable<FDate> getPreviousKeys(final FDate key, final int shiftBackUnits) {
        return null;
    }

}
