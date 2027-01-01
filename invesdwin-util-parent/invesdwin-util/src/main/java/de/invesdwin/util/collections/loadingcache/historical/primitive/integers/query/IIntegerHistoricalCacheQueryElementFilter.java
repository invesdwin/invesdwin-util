package de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query;

import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerHistoricalEntry;
import de.invesdwin.util.time.date.FDate;

public interface IIntegerHistoricalCacheQueryElementFilter {

    boolean isValid(FDate valueKey, IIntegerHistoricalEntry entry);

}
