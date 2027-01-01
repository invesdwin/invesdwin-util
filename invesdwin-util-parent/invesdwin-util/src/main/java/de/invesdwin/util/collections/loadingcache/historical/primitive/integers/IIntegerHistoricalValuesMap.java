package de.invesdwin.util.collections.loadingcache.historical.primitive.integers;

import de.invesdwin.util.collections.loadingcache.ILoadingCache;
import de.invesdwin.util.time.date.FDate;

public interface IIntegerHistoricalValuesMap extends ILoadingCache<FDate, IIntegerHistoricalEntry> {

    void putDirectly(FDate key, IIntegerHistoricalEntry value);

}
