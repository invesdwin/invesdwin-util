package de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query;

import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerEntry;
import de.invesdwin.util.time.date.FDate;

public interface IIntegerHistoricalCacheQueryElementFilter {

    boolean isValid(FDate valueKey, IIntegerEntry entry);

}
