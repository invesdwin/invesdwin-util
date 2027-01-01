package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles;

import de.invesdwin.util.collections.loadingcache.ILoadingCache;
import de.invesdwin.util.time.date.FDate;

public interface IDoubleHistoricalValuesMap extends ILoadingCache<FDate, IDoubleEntry> {

    void putDirectly(FDate key, IDoubleEntry value);

}
