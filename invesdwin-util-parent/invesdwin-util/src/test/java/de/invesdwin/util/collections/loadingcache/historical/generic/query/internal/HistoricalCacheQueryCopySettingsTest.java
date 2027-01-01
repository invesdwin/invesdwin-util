package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal;

import java.util.concurrent.atomic.AtomicInteger;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.loadingcache.historical.generic.AGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryWithFuture;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDateBuilder;

//CHECKSTYLE:OFF
@NotThreadSafe
public class HistoricalCacheQueryCopySettingsTest {
    //CHECKSTYLE:ON

    private static final long DAY_MILLIS = 24L * 60L * 60L * 1000L;
    private static final long BASE_MILLIS = FDateBuilder.newDate(2000, 1, 1).millisValue();

    @Test
    public void copyQuerySettingsRebuildsCachedKeyInterceptorsWithCopiedFilterAndAssertMode() {
        final DelegateCache delegateCache = new DelegateCache();
        final ParentCache parent = new ParentCache(delegateCache);

        final AtomicInteger oldBaseCalls = new AtomicInteger();
        final AtomicInteger newBaseCalls = new AtomicInteger();
        final IGenericHistoricalCacheQueryElementFilter<FDate> oldBaseFilter = (key, value) -> {
            oldBaseCalls.incrementAndGet();
            return true;
        };
        final IGenericHistoricalCacheQueryElementFilter<FDate> newBaseFilter = (key, value) -> {
            newBaseCalls.incrementAndGet();
            return true;
        };
        final IGenericHistoricalCacheQuery<FDate> baseQuery = parent.query();
        baseQuery.setElementFilter(oldBaseFilter);
        Assertions.assertThat(baseQuery.getKey(day(2))).isNotNull();
        Assertions.assertThat(oldBaseCalls.get()).isGreaterThan(0);
        Assertions.assertThat(baseQuery.getAssertValue())
                .isSameAs(GenericHistoricalCacheAssertValue.ASSERT_VALUE_WITHOUT_FUTURE);

        final IGenericHistoricalCacheQuery<FDate> other = parent.query().setFutureNullEnabled();
        other.setElementFilter(newBaseFilter);
        baseQuery.copyQuerySettings(other);
        Assertions.assertThat(baseQuery.getAssertValue())
                .as("copied assert mode must be observable after rebuilding the base interceptor")
                .isSameAs(GenericHistoricalCacheAssertValue.ASSERT_VALUE_WITH_FUTURE_NULL);
        Assertions.assertThat(baseQuery.getElementFilter()).isSameAs(newBaseFilter);

        final int oldCallsBeforeRebuild = oldBaseCalls.get();
        Assertions.assertThat(baseQuery.getKey(day(2))).isNotNull();
        Assertions.assertThat(newBaseCalls.get())
                .as("rebuilt base key interceptor must filter with the newly copied settings")
                .isGreaterThan(0);
        Assertions.assertThat(oldBaseCalls.get())
                .as("the replaced base interceptor must stop consulting the old filter")
                .isEqualTo(oldCallsBeforeRebuild);

        final AtomicInteger oldFutureCalls = new AtomicInteger();
        final AtomicInteger newFutureCalls = new AtomicInteger();
        final IGenericHistoricalCacheQueryElementFilter<FDate> oldFutureFilter = (key, value) -> {
            oldFutureCalls.incrementAndGet();
            return true;
        };
        final IGenericHistoricalCacheQueryElementFilter<FDate> newFutureFilter = (key, value) -> {
            newFutureCalls.incrementAndGet();
            return true;
        };
        final IGenericHistoricalCacheQueryWithFuture<FDate> futureQuery = parent.query().setFutureEnabled();
        futureQuery.setElementFilter(oldFutureFilter);
        Assertions.assertThat(futureQuery.getNextKey(day(2), 1)).isEqualTo(day(3));
        Assertions.assertThat(oldFutureCalls.get()).isGreaterThan(0);

        final IGenericHistoricalCacheQueryWithFuture<FDate> otherFuture = parent.query().setFutureEnabled();
        otherFuture.setElementFilter(newFutureFilter);
        futureQuery.copyQuerySettings(otherFuture);
        final int oldFutureCallsBeforeRebuild = oldFutureCalls.get();
        Assertions.assertThat(futureQuery.getNextKey(day(2), 1)).isEqualTo(day(3));
        Assertions.assertThat(newFutureCalls.get())
                .as("rebuilt future key interceptor must filter with the newly copied settings")
                .isGreaterThan(0);
        Assertions.assertThat(oldFutureCalls.get())
                .as("the replaced future interceptor must stop consulting the old filter")
                .isEqualTo(oldFutureCallsBeforeRebuild);
    }

    /**
     * A default-filter query caches the delegate shift-key interceptor; copying a custom-filtered query onto it must
     * drop that cached interceptor before the new filter can be consulted.
     */
    @Test
    public void copyQuerySettingsClearsCachedDelegateKeysInterceptorBeforeFilterChange() {
        final DelegateCache delegateCache = new DelegateCache();
        final ParentCache parent = new ParentCache(delegateCache);
        final IGenericHistoricalCacheQuery<FDate> defaultQuery = parent.query();
        Assertions.assertThat(defaultQuery.getKey(day(2))).isNotNull();

        final AtomicInteger newCalls = new AtomicInteger();
        final IGenericHistoricalCacheQueryElementFilter<FDate> newFilter = (key, value) -> {
            newCalls.incrementAndGet();
            return true;
        };
        final IGenericHistoricalCacheQuery<FDate> filtered = parent.query();
        filtered.setElementFilter(newFilter);
        defaultQuery.copyQuerySettings(filtered);
        Assertions.assertThat(defaultQuery.getKey(day(2))).isNotNull();
        Assertions.assertThat(newCalls.get())
                .as("the cached delegate key interceptor must be invalidated before the copied filter is used")
                .isGreaterThan(0);
    }

    private static FDate day(final int day) {
        return new FDate(BASE_MILLIS + day * DAY_MILLIS, 0);
    }

    private static class ParentCache extends AGenericHistoricalCache<FDate> {
        ParentCache(final IGenericHistoricalCache<FDate> delegateCache) {
            setShiftKeyDelegate(delegateCache, true);
        }

        @Override
        protected IEvaluateGenericFDate<FDate> newLoadValue() {
            return pKey -> null;
        }

        @Override
        protected FDate innerExtractKey(final FDate value) {
            return value;
        }

        @Override
        protected FDate innerCalculatePreviousKey(final FDate key) {
            return key.addDays(-1);
        }

        @Override
        protected FDate innerCalculateNextKey(final FDate key) {
            return key.addDays(1);
        }
    }

    private static final class DelegateCache extends AGenericHistoricalCache<FDate> {
        @Override
        protected IEvaluateGenericFDate<FDate> newLoadValue() {
            return pKey -> pKey.asFDate();
        }

        @Override
        protected FDate innerExtractKey(final FDate value) {
            return value;
        }

        @Override
        protected FDate innerCalculatePreviousKey(final FDate key) {
            return key.addDays(-1);
        }

        @Override
        protected FDate innerCalculateNextKey(final FDate key) {
            return key.addDays(1);
        }
    }
}
