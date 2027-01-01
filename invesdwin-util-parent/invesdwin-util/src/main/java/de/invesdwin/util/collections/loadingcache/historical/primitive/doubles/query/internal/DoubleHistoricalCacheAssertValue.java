package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.internal;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleHistoricalEntry;
import de.invesdwin.util.time.date.FDate;

@Immutable
public enum DoubleHistoricalCacheAssertValue {
    WITH_FUTURE() {
        @Override
        public IDoubleHistoricalEntry assertValue(final IDoubleHistoricalCacheInternalMethods parent, final FDate key,
                final IDoubleHistoricalEntry entry) {
            return entry;
        }
    },
    WITH_FUTURE_NULL() {
        @Override
        public IDoubleHistoricalEntry assertValue(final IDoubleHistoricalCacheInternalMethods parent, final FDate key,
                final IDoubleHistoricalEntry entry) {
            if (entry != null && entry.getKey().isAfterNotNullSafe(key)) {
                return null;
            }
            return entry;
        }
    },
    WITHOUT_FUTURE() {
        @Override
        public IDoubleHistoricalEntry assertValue(final IDoubleHistoricalCacheInternalMethods parent, final FDate key,
                final IDoubleHistoricalEntry entry) {
            if (entry != null && entry.getKey().isAfterNotNullSafe(key)) {
                throw new IllegalArgumentException("Value key [" + entry.getKey() + "] is after requested key [" + key
                        + "]. Thus it comes from the future, which is not allowed!");
            }
            return entry;
        }
    };

    public abstract IDoubleHistoricalEntry assertValue(IDoubleHistoricalCacheInternalMethods parent, FDate key,
            IDoubleHistoricalEntry entry);

}
