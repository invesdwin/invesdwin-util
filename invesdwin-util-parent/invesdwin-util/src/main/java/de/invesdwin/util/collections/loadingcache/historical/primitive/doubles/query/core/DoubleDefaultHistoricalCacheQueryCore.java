package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.core;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.loadingcache.historical.primitive.APrimitiveDefaultHistoricalCacheQueryCore;
import de.invesdwin.util.collections.loadingcache.historical.query.HistoricalCacheAssertValue;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.IDoubleHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;

@Immutable
public class DoubleDefaultHistoricalCacheQueryCore
        extends APrimitiveDefaultHistoricalCacheQueryCore<IDoubleEntry, IDoubleHistoricalCacheQuery, IDoubleHistoricalCacheInternalMethods>
        implements IDoubleHistoricalCacheQueryCore {

    public DoubleDefaultHistoricalCacheQueryCore(final IDoubleHistoricalCacheInternalMethods parent) {
        super(parent);
    }

    @Override
    public double getValue(final IDoubleHistoricalCacheQuery query, final FDate key, final HistoricalCacheAssertValue assertValue) {
        if (key == null) {
            return Double.NaN;
        }
        final IDoubleEntry entry = getEntry(query, key, assertValue);
        if (entry == null || !entry.isValuePresent()) {
            return Double.NaN;
        }
        return entry.getValue();
    }

    @Override
    public void putPrevious(final FDate previousKey, final double value, final FDate valueKey) {
        //noop: the default core retains no query window
    }

}
