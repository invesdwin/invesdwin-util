package de.invesdwin.util.collections.loadingcache.historical.primitive.integers;

import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.IFDateProvider;

public interface IIntegerHistoricalCacheExtractKeyProvider {

    FDate extractKey(IFDateProvider key, int value);

}
