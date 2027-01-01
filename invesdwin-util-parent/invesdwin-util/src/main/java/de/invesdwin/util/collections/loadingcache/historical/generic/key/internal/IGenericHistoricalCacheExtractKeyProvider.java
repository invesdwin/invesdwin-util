package de.invesdwin.util.collections.loadingcache.historical.generic.key.internal;

import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.IFDateProvider;

@FunctionalInterface
public interface IGenericHistoricalCacheExtractKeyProvider<V> {

    FDate extractKey(IFDateProvider key, V value);

}
