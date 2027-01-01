package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query.internal;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanEntry;
import de.invesdwin.util.time.date.FDate;

@Immutable
public enum BooleanHistoricalCacheAssertValue {
    WITH_FUTURE() {
        @Override
        public IBooleanEntry assertValue(final IBooleanHistoricalCacheInternalMethods parent, final FDate key,
                final IBooleanEntry entry) {
            return entry;
        }
    },
    WITH_FUTURE_NULL() {
        @Override
        public IBooleanEntry assertValue(final IBooleanHistoricalCacheInternalMethods parent, final FDate key,
                final IBooleanEntry entry) {
            if (entry != null && entry.getKey().isAfterNotNullSafe(key)) {
                return null;
            }
            return entry;
        }
    },
    WITHOUT_FUTURE() {
        @Override
        public IBooleanEntry assertValue(final IBooleanHistoricalCacheInternalMethods parent, final FDate key,
                final IBooleanEntry entry) {
            if (entry != null && entry.getKey().isAfterNotNullSafe(key)) {
                throw new IllegalArgumentException("Value key [" + entry.getKey() + "] is after requested key [" + key
                        + "]. Thus it comes from the future, which is not allowed!");
            }
            return entry;
        }
    };

    public abstract IBooleanEntry assertValue(IBooleanHistoricalCacheInternalMethods parent, FDate key,
            IBooleanEntry entry);

}
