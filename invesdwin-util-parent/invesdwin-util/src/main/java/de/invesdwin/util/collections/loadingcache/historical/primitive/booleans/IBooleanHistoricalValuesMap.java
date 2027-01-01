package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans;

import de.invesdwin.util.collections.loadingcache.ILoadingCache;
import de.invesdwin.util.time.date.FDate;

public interface IBooleanHistoricalValuesMap extends ILoadingCache<FDate, IBooleanEntry> {

    void putDirectly(FDate key, IBooleanEntry value);

}
