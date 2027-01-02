package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query.core;

import de.invesdwin.util.collections.loadingcache.historical.primitive.IPrimitiveHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query.IBooleanHistoricalCacheQueryElementFilter;

public interface IBooleanHistoricalCacheQueryInternalMethods
        extends IPrimitiveHistoricalCacheQuery<IBooleanEntry> {

    @Override
    IBooleanHistoricalCacheQueryElementFilter getElementFilter();

}
