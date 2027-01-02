package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query.core;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.loadingcache.historical.primitive.APrimitiveDefaultHistoricalCacheQueryCore;
import de.invesdwin.util.collections.loadingcache.historical.query.HistoricalCacheAssertValue;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query.IBooleanHistoricalCacheQuery;
import de.invesdwin.util.math.Booleans;
import de.invesdwin.util.time.date.FDate;

@Immutable
public class BooleanDefaultHistoricalCacheQueryCore
        extends APrimitiveDefaultHistoricalCacheQueryCore<IBooleanEntry, IBooleanHistoricalCacheQuery, IBooleanHistoricalCacheInternalMethods>
        implements IBooleanHistoricalCacheQueryCore {

    public BooleanDefaultHistoricalCacheQueryCore(final IBooleanHistoricalCacheInternalMethods parent) {
        super(parent);
    }

    @Override
    public boolean getValue(final IBooleanHistoricalCacheQuery query, final FDate key, final HistoricalCacheAssertValue assertValue) {
        if (key == null) {
            return Booleans.DEFAULT_MISSING_VALUE;
        }
        final IBooleanEntry entry = getEntry(query, key, assertValue);
        if (entry == null || !entry.isValuePresent()) {
            return Booleans.DEFAULT_MISSING_VALUE;
        }
        return entry.getValue();
    }

    @Override
    public void putPrevious(final FDate previousKey, final boolean value, final FDate valueKey) {
        //noop: the default core retains no query window
    }

}
