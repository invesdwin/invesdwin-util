package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.core;

import de.invesdwin.util.collections.loadingcache.historical.primitive.IPrimitiveHistoricalCacheQueryCore;
import de.invesdwin.util.collections.loadingcache.historical.query.HistoricalCacheAssertValue;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.IDoubleHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;

public interface IDoubleHistoricalCacheQueryCore
        extends IPrimitiveHistoricalCacheQueryCore<IDoubleEntry, IDoubleHistoricalCacheQuery, IDoubleHistoricalCacheInternalMethods> {

    double getValue(IDoubleHistoricalCacheQuery query, FDate key, HistoricalCacheAssertValue assertValue);

    void putPrevious(FDate previousKey, double value, FDate valueKey);

}
