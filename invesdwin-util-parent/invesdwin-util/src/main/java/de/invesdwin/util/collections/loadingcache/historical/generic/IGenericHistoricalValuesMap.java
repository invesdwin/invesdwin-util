package de.invesdwin.util.collections.loadingcache.historical.generic;

import de.invesdwin.util.collections.loadingcache.ILoadingCache;
import de.invesdwin.util.time.date.FDate;

public interface IGenericHistoricalValuesMap<V> extends ILoadingCache<FDate, IGenericHistoricalEntry<V>> {

    void putDirectly(FDate key, IGenericHistoricalEntry<V> value);

}
