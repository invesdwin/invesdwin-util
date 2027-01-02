package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query.core;

import de.invesdwin.util.collections.loadingcache.historical.primitive.IPrimitiveHistoricalCacheQueryCore;
import de.invesdwin.util.collections.loadingcache.historical.query.HistoricalCacheAssertValue;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query.IBooleanHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;

public interface IBooleanHistoricalCacheQueryCore
        extends IPrimitiveHistoricalCacheQueryCore<IBooleanEntry, IBooleanHistoricalCacheQuery, IBooleanHistoricalCacheInternalMethods> {

    boolean getValue(IBooleanHistoricalCacheQuery query, FDate key, HistoricalCacheAssertValue assertValue);

    void putPrevious(FDate previousKey, boolean value, FDate valueKey);

}
