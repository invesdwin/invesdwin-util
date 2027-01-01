package de.invesdwin.util.collections.loadingcache.historical.generic.interceptor;

import java.util.Optional;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.impl.ShiftForwardUnitsLoop;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.impl.ShiftForwardUnitsLoopIterator;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDates;

@Immutable
public class RangeGenericHistoricalCacheNextQueryInterceptor<V> implements IGenericHistoricalCacheNextQueryInterceptor<V> {

    private final IGenericHistoricalCacheRangeQueryInterceptor<V> rangeQueryInterceptor;

    public RangeGenericHistoricalCacheNextQueryInterceptor(
            final IGenericHistoricalCacheRangeQueryInterceptor<V> rangeQueryInterceptor) {
        this.rangeQueryInterceptor = rangeQueryInterceptor;
    }

    @Override
    public Optional<? extends IGenericHistoricalEntry<V>> getNextEntry(final FDate key, final int shiftForwardUnits) {
        final FDate to = getNextKeyForRangeTo(key, shiftForwardUnits);
        final ICloseableIterable<? extends IGenericHistoricalEntry<V>> delegate = rangeQueryInterceptor.getEntries(key, to);
        if (delegate == null) {
            return null;
        }
        final ShiftForwardUnitsLoop<IGenericHistoricalEntry<V>> loop = new ShiftForwardUnitsLoop<IGenericHistoricalEntry<V>>(key,
                shiftForwardUnits, IGenericHistoricalEntry::getKey);
        loop.loop(delegate);
        return Optional.ofNullable(loop.getNextValue());
    }

    @Override
    public ICloseableIterable<? extends IGenericHistoricalEntry<V>> getNextEntries(final FDate key,
            final int shiftForwardUnits) {
        //it would be better if the iterator call would do the to range query check, but we can not return null in there
        final FDate to = getNextKeyForRangeTo(key, shiftForwardUnits);
        final ICloseableIterable<? extends IGenericHistoricalEntry<V>> delegate = rangeQueryInterceptor.getEntries(key, to);
        if (delegate == null) {
            return null;
        }
        return new ICloseableIterable<IGenericHistoricalEntry<V>>() {
            @Override
            public ICloseableIterator<IGenericHistoricalEntry<V>> iterator() {
                return new ShiftForwardUnitsLoopIterator<IGenericHistoricalEntry<V>>(key, shiftForwardUnits,
                        IGenericHistoricalEntry::getKey, delegate.iterator());
            }
        };
    }

    /**
     * Override this to provide a more sensible range to. Though FDates.MAX should be ok in all cases and doing another
     * query for this here would just cause additional overhead. Thus it is not recommended to override this method.
     */
    protected FDate getNextKeyForRangeTo(final FDate key, final int shiftForwardUnits) {
        return FDates.MAX_DATE;
    }
}
