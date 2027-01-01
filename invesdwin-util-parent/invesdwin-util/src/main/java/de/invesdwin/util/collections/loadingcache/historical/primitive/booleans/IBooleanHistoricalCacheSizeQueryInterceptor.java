package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans;

import de.invesdwin.util.time.date.FDate;

public interface IBooleanHistoricalCacheSizeQueryInterceptor {

    long size(FDate from, FDate to);

}
