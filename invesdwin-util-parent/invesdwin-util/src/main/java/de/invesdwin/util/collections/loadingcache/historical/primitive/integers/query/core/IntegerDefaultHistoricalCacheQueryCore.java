package de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query.core;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.loadingcache.historical.primitive.APrimitiveDefaultHistoricalCacheQueryCore;
import de.invesdwin.util.collections.loadingcache.historical.query.HistoricalCacheAssertValue;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query.IIntegerHistoricalCacheQuery;
import de.invesdwin.util.math.Integers;
import de.invesdwin.util.time.date.FDate;

@Immutable
public class IntegerDefaultHistoricalCacheQueryCore
        extends APrimitiveDefaultHistoricalCacheQueryCore<IIntegerEntry, IIntegerHistoricalCacheQuery, IIntegerHistoricalCacheInternalMethods>
        implements IIntegerHistoricalCacheQueryCore {

    public IntegerDefaultHistoricalCacheQueryCore(final IIntegerHistoricalCacheInternalMethods parent) {
        super(parent);
    }

    @Override
    public int getValue(final IIntegerHistoricalCacheQuery query, final FDate key, final HistoricalCacheAssertValue assertValue) {
        if (key == null) {
            return Integers.DEFAULT_MISSING_VALUE;
        }
        final IIntegerEntry entry = getEntry(query, key, assertValue);
        if (entry == null || !entry.isValuePresent()) {
            return Integers.DEFAULT_MISSING_VALUE;
        }
        return entry.getValue();
    }

    @Override
    public void putPrevious(final FDate previousKey, final int value, final FDate valueKey) {
        //noop: the default core retains no query window
    }

}
