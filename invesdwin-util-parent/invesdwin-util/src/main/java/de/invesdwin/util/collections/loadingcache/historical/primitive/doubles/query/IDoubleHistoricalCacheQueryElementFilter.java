package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query;

import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleHistoricalEntry;
import de.invesdwin.util.time.date.FDate;

public interface IDoubleHistoricalCacheQueryElementFilter {

    boolean isValid(FDate valueKey, IDoubleHistoricalEntry entry);

}
