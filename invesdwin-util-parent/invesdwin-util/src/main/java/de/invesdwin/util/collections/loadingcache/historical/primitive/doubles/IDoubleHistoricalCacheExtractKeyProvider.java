package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles;

import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.IFDateProvider;

public interface IDoubleHistoricalCacheExtractKeyProvider {

    FDate extractKey(IFDateProvider key, double value);

}
