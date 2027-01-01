package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query;

import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanHistoricalEntry;
import de.invesdwin.util.time.date.FDate;

public interface IBooleanHistoricalCacheQueryElementFilter {

    boolean isValid(FDate valueKey, IBooleanHistoricalEntry entry);

}
