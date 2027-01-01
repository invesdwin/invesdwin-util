package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query;

import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleEntry;
import de.invesdwin.util.time.date.FDate;

public interface IDoubleHistoricalCacheQueryElementFilter {

    boolean isValid(FDate valueKey, IDoubleEntry entry);

}
