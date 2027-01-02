package de.invesdwin.util.collections.loadingcache.historical.generic.query;

import de.invesdwin.util.time.date.FDate;

public interface IGenericHistoricalCacheQueryElementFilter<V> {

    boolean isValid(FDate valueKey, V value);

    /**
     * Filters that accept every value and exist only to disable filtering can opt out of the filter walk explicitly.
     */
    default boolean isDisabled() {
        return false;
    }

}
