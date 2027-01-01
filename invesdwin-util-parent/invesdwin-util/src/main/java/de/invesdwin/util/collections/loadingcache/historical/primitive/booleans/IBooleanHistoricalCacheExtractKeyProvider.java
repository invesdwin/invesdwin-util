package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans;

import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.IFDateProvider;

public interface IBooleanHistoricalCacheExtractKeyProvider {

    FDate extractKey(IFDateProvider key, boolean value);

}
