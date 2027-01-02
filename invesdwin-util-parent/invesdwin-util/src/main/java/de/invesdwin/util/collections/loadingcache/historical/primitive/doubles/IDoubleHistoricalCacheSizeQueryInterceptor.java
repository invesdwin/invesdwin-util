package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles;

import de.invesdwin.util.time.date.FDate;

public interface IDoubleHistoricalCacheSizeQueryInterceptor {

    long size(FDate from, FDate to);

}
