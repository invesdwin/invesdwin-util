package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.time.date.FDate;

@Immutable
public enum GenericHistoricalCacheAssertValue {
    ASSERT_VALUE_WITH_FUTURE() {
        @Override
        public <V> IGenericHistoricalEntry<V> assertValue(final IGenericHistoricalCacheInternalMethods<V> parent, final FDate key,
                final IGenericHistoricalEntry<V> entry) {
            return entry;
        }

    },
    ASSERT_VALUE_WITH_FUTURE_NULL() {
        @Override
        public <V> IGenericHistoricalEntry<V> assertValue(final IGenericHistoricalCacheInternalMethods<V> parent, final FDate key,
                final IGenericHistoricalEntry<V> entry) {
            if (entry != null && entry.getKey().isAfterNotNullSafe(key)) {
                return null;
            }
            return entry;
        }
    },
    ASSERT_VALUE_WITHOUT_FUTURE() {
        @Override
        public <V> IGenericHistoricalEntry<V> assertValue(final IGenericHistoricalCacheInternalMethods<V> parent, final FDate key,
                final IGenericHistoricalEntry<V> entry) {
            if (entry != null && entry.getKey().isAfterNotNullSafe(key)) {
                throw new IllegalArgumentException("Value key [" + entry.getKey() + "] is after requested key [" + key
                        + "]. Thus it comes from the future, which is not allowed!");
            }
            return entry;
        }
    };

    public abstract <V> IGenericHistoricalEntry<V> assertValue(IGenericHistoricalCacheInternalMethods<V> parent, FDate key,
            IGenericHistoricalEntry<V> entry);

}
