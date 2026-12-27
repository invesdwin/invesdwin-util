package de.invesdwin.util.collections.loadingcache.historical.key.internal;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.loadingcache.historical.AHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.IHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.IHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.IValuesMap;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDateBuilder;

//CHECKSTYLE:OFF
@NotThreadSafe
public class DelegateShiftKeyMemoTest {
    //CHECKSTYLE:ON

    private static final long DAY_MILLIS = 24L * 60L * 60L * 1000L;
    private static final long BASE_MILLIS = FDateBuilder.newDate(2000, 1, 1).millisValue();

    @Test
    public void repeatedPreviousStepSkipsDelegateLookupAndClearsMemoOnDelegateClear() {
        final DelegateFixture delegateCache = new DelegateFixture();
        final ParentFixture parent = new ParentFixture(delegateCache);
        final FDate key = day(5);
        Assertions.assertThat(parent.previous(key)).isEqualTo(day(4));
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(1);
        Assertions.assertThat(parent.previous(key)).isEqualTo(day(4));
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(1);
        Assertions.assertThat(parent.previous(day(6))).isEqualTo(day(5));
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(2);
        delegateCache.clear();
        Assertions.assertThat(parent.previous(key)).isEqualTo(day(4));
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(3);
    }

    @Test
    public void repeatedNextStepSkipsDelegateLookupAndClearsMemoOnDelegateClear() {
        final DelegateFixture delegateCache = new DelegateFixture();
        final ParentFixture parent = new ParentFixture(delegateCache);
        final FDate key = day(5);
        Assertions.assertThat(parent.next(key)).isEqualTo(day(6));
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(1);
        Assertions.assertThat(parent.next(key)).isEqualTo(day(6));
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(1);
        Assertions.assertThat(parent.next(day(4))).isEqualTo(day(5));
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(2);
        delegateCache.clear();
        Assertions.assertThat(parent.next(key)).isEqualTo(day(6));
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(3);
    }

    @Test
    public void computedNullPreviousMemoizationStillSkipsDelegateLookup() {
        final DelegateFixture delegateCache = new DelegateFixture();
        delegateCache.setNullPreviousDay(5);
        final ParentFixture parent = new ParentFixture(delegateCache);
        final FDate key = day(5);
        Assertions.assertThat(parent.previous(key)).isNull();
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(1);
        Assertions.assertThat(parent.previous(key)).isNull();
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(1);
    }

    private static FDate day(final int day) {
        return new FDate(BASE_MILLIS + day * DAY_MILLIS, 0);
    }

    private static class ParentFixture extends AHistoricalCache<FDate> {
        ParentFixture(final IHistoricalCache<FDate> delegateCache) {
            setShiftKeyDelegate(delegateCache, true);
        }

        FDate previous(final FDate key) {
            return calculatePreviousKey(key);
        }

        FDate next(final FDate key) {
            return calculateNextKey(key);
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

    private static class DelegateFixture extends AHistoricalCache<FDate> {
        private final AtomicInteger computeIfAbsentCalls = new AtomicInteger();
        private int nullPreviousDay = -1;

        DelegateFixture() {
        }

        void setNullPreviousDay(final int nullPreviousDay) {
            this.nullPreviousDay = nullPreviousDay;
        }

        int computeIfAbsentCalls() {
            return computeIfAbsentCalls.intValue();
        }

        @Override
        protected IValuesMap<FDate> newValuesMap() {
            return new CountingValuesMap();
        }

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
            final int day = (int) ((key.millisValue() - BASE_MILLIS) / DAY_MILLIS);
            if (day == nullPreviousDay) {
                return null;
            }
            return key.addDays(-1);
        }

        @Override
        protected FDate innerCalculateNextKey(final FDate key) {
            return key.addDays(1);
        }

        private final class CountingValuesMap extends ValuesMap {
            @Override
            public IHistoricalEntry<FDate> computeIfAbsent(final FDate key,
                    final Function<FDate, IHistoricalEntry<FDate>> mappingFunction) {
                computeIfAbsentCalls.incrementAndGet();
                return super.computeIfAbsent(key, mappingFunction);
            }
        }
    }
}
