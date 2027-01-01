package de.invesdwin.util.collections.loadingcache.historical.generic.query;

import de.invesdwin.util.time.date.FDate;

public interface IGenericHistoricalCacheQueryElementFilter<V> {

    boolean isValid(FDate valueKey, V value);

}
