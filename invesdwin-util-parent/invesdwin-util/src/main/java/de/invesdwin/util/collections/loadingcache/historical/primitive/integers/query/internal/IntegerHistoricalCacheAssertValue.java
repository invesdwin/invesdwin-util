package de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query.internal;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerHistoricalEntry;
import de.invesdwin.util.time.date.FDate;

@Immutable
public enum IntegerHistoricalCacheAssertValue {
    WITH_FUTURE() {
        @Override
        public IIntegerHistoricalEntry assertValue(final IIntegerHistoricalCacheInternalMethods parent, final FDate key,
                final IIntegerHistoricalEntry entry) {
            return entry;
        }
    },
    WITH_FUTURE_NULL() {
        @Override
        public IIntegerHistoricalEntry assertValue(final IIntegerHistoricalCacheInternalMethods parent, final FDate key,
                final IIntegerHistoricalEntry entry) {
            if (entry != null && entry.getKey().isAfterNotNullSafe(key)) {
                return null;
            }
            return entry;
        }
    },
    WITHOUT_FUTURE() {
        @Override
        public IIntegerHistoricalEntry assertValue(final IIntegerHistoricalCacheInternalMethods parent, final FDate key,
                final IIntegerHistoricalEntry entry) {
            if (entry != null && entry.getKey().isAfterNotNullSafe(key)) {
                throw new IllegalArgumentException("Value key [" + entry.getKey() + "] is after requested key [" + key
                        + "]. Thus it comes from the future, which is not allowed!");
            }
            return entry;
        }
    };

    public abstract IIntegerHistoricalEntry assertValue(IIntegerHistoricalCacheInternalMethods parent, FDate key,
            IIntegerHistoricalEntry entry);

}
