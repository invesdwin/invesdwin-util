package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles;

import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheShiftKeyProvider;
import de.invesdwin.util.time.date.FDate;

public interface IDoubleHistoricalCacheShiftKeyProvider extends IBaseHistoricalCacheShiftKeyProvider {

    IDoubleEntry maybeWrap(FDate key, double value);

    IDoubleEntry maybeWrap(FDate key, IDoubleEntry value);

    IDoubleEntry maybeWrapMissing(FDate key);

    IDoubleEntry put(FDate previousKey, FDate valueKey, double value, IDoubleEntry shiftKeyValueEntry,
            FDate nextKey);

    IDoubleEntry put(FDate key, IDoubleEntry value);

    IDoubleEntry put(FDate key, double value);
    IDoubleEntry putMissing(FDate previousKey, FDate valueKey, IDoubleEntry shiftKeyValueEntry,
            FDate nextKey);

}
