package de.invesdwin.util.collections.loadingcache.historical.generic.interceptor;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.Iterables;
import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.lang.string.description.TextDescription;
import de.invesdwin.util.log.ILog;
import de.invesdwin.util.log.adaptor.Log4j2DelegateLog;
import de.invesdwin.util.time.date.FDate;

@Immutable
public class RangeGenericHistoricalCacheSizeQueryInterceptor implements IGenericHistoricalCacheSizeQueryInterceptor {

    private static final ILog LOG = new Log4j2DelegateLog(RangeGenericHistoricalCacheSizeQueryInterceptor.class);

    private final IGenericHistoricalCache<?> parent;
    private final IGenericHistoricalCacheRangeQueryInterceptor<?> rangeQueryInterceptor;

    public RangeGenericHistoricalCacheSizeQueryInterceptor(final IGenericHistoricalCache<?> parent,
            final IGenericHistoricalCacheRangeQueryInterceptor<?> rangeQueryInterceptor) {
        this.parent = parent;
        this.rangeQueryInterceptor = rangeQueryInterceptor;
    }

    @Override
    public long size(final FDate from, final FDate to) {
        final ICloseableIterable<? extends IGenericHistoricalEntry<?>> delegate = rangeQueryInterceptor.getEntries(from, to);
        if (delegate == null) {
            return Long.MIN_VALUE;
        }
        return Iterables.sizeLong(LOG, new TextDescription("%s.size(%s, %s, %s)",
                RangeGenericHistoricalCacheSizeQueryInterceptor.class.getSimpleName(), parent, from, to), delegate);
    }

}
