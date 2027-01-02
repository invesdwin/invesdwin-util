package de.invesdwin.util.collections.loadingcache.historical.primitive.integers;

import de.invesdwin.util.time.date.FDate;

public interface IIntegerHistoricalCacheSizeQueryInterceptor {

    long size(FDate from, FDate to);

}
