package de.invesdwin.util.collections.loadingcache.historical.query;

import de.invesdwin.util.collections.loadingcache.historical.primitive.IPrimitiveHistoricalEntry;
import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.time.date.FDate;

@Immutable
public enum HistoricalCacheAssertValue {
    ASSERT_VALUE_WITH_FUTURE() {
        @Override
        protected boolean accepts(final FDate key, final FDate entryKey) {
            return true;
        }
    },
    ASSERT_VALUE_WITH_FUTURE_NULL() {
        @Override
        protected boolean accepts(final FDate key, final FDate entryKey) {
            if (entryKey != null && entryKey.isAfterNotNullSafe(key)) {
                return false;
            }
            return true;
        }
    },
    ASSERT_VALUE_WITHOUT_FUTURE() {
        @Override
        protected boolean accepts(final FDate key, final FDate entryKey) {
            if (entryKey != null && entryKey.isAfterNotNullSafe(key)) {
                throw new IllegalArgumentException("Value key [" + entryKey + "] is after requested key [" + key
                        + "]. Thus it comes from the future, which is not allowed!");
            }
            return true;
        }
    };

    protected abstract boolean accepts(FDate key, FDate entryKey);

    public <V> IGenericHistoricalEntry<V> assertValue(final FDate key, final IGenericHistoricalEntry<V> entry) {
        return accepts(key, entry == null ? null : entry.getKey()) ? entry : null;
    }

    public <E extends IPrimitiveHistoricalEntry> E assertValue(final FDate key, final E entry) {
        return accepts(key, entry == null ? null : entry.getKey()) ? entry : null;
    }

}
