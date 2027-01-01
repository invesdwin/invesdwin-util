package de.invesdwin.util.collections.loadingcache.historical.generic.key.internal;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.loadingcache.historical.generic.AGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalValuesMap;
import de.invesdwin.util.lang.reflection.Reflections;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDateBuilder;

//CHECKSTYLE:OFF
@NotThreadSafe
public class DelegateShiftKeyRefreshTest {
    //CHECKSTYLE:ON

    private static final long DAY_MILLIS = 24L * 60L * 60L * 1000L;
    private static final long BASE_MILLIS = FDateBuilder.newDate(2000, 1, 1).millisValue();

    @Test
    @SuppressWarnings("deprecation")
    public void directPreviousAndNextStepsRefreshAfterDelegateEntryRemoval() {
        final DelegateFixture delegateCache = new DelegateFixture();
        final ParentFixture parent = new ParentFixture(delegateCache);
        final FDate key = day(5);
        Assertions.assertThat(parent.previous(key)).isEqualTo(day(4));
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(1);
        Assertions.assertThat(parent.previous(key))
                .as("a repeated direct delegation must resolve through the delegate, not a provider cache")
                .isEqualTo(day(4));
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(2);

        delegateCache.setPreviousOffsetDays(-2);
        delegateCache.remove(key);
        Assertions.assertThat(parent.previous(key))
                .as("removing only the delegate entry must expose the new predecessor without a cache clear")
                .isEqualTo(day(3));
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(3);

        delegateCache.setPreviousOffsetDays(-1);
        delegateCache.remove(key);
        Assertions.assertThat(parent.previous(key)).isEqualTo(day(4));
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(4);

        Assertions.assertThat(parent.next(key)).isEqualTo(day(6));
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(5);
        Assertions.assertThat(parent.next(key)).isEqualTo(day(6));
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(6);

        delegateCache.setNextOffsetDays(2);
        delegateCache.remove(key);
        Assertions.assertThat(parent.next(key))
                .as("removing only the delegate entry must expose the new successor without a cache clear")
                .isEqualTo(day(7));
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(7);

        delegateCache.setNextOffsetDays(1);
        delegateCache.remove(key);
        Assertions.assertThat(parent.next(key)).isEqualTo(day(6));
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(8);
    }

    @Test
    @SuppressWarnings("deprecation")
    public void computedNullPreviousAndNextLinksRefreshWhenDelegateResolvesThem() {
        final DelegateFixture delegateCache = new DelegateFixture();
        delegateCache.setNullPreviousDay(5);
        final ParentFixture parent = new ParentFixture(delegateCache);
        final FDate key = day(5);
        Assertions.assertThat(parent.previous(key)).isNull();
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(1);
        Assertions.assertThat(parent.previous(key))
                .as("a computed-null predecessor must not be replayed by a provider cache")
                .isNull();
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(2);

        delegateCache.setNullPreviousDay(-1);
        delegateCache.remove(key);
        Assertions.assertThat(parent.previous(key))
                .as("the delegate entry removal must expose a predecessor once one becomes resolvable")
                .isEqualTo(day(4));
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(3);
        Assertions.assertThat(parent.previous(key)).isEqualTo(day(4));
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(4);

        delegateCache.setNullNextDay(5);
        Assertions.assertThat(parent.next(key)).isNull();
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(5);
        Assertions.assertThat(parent.next(key))
                .as("a computed-null successor must not be replayed by a provider cache")
                .isNull();
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(6);

        delegateCache.setNullNextDay(-1);
        delegateCache.remove(key);
        Assertions.assertThat(parent.next(key))
                .as("the delegate entry removal must expose a successor once one becomes resolvable")
                .isEqualTo(day(6));
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(7);
        Assertions.assertThat(parent.next(key)).isEqualTo(day(6));
        Assertions.assertThat(delegateCache.computeIfAbsentCalls()).isEqualTo(8);
    }

    @Test
    @SuppressWarnings("deprecation")
    public void nestedDelegateUnwrapsAndRefreshesWithoutProviderMemo() {
        final DelegateFixture deepest = new DelegateFixture();
        final ParentFixture middle = new ParentFixture(deepest);
        final ParentFixture outer = new ParentFixture(middle);
        final DelegateGenericHistoricalCacheShiftKeyProvider<?> provider = shiftKeyProvider(outer);
        Assertions.assertThat(Reflections.getFieldValue(provider, "delegateCache")).isSameAs(middle);
        Assertions.assertThat(Reflections.getFieldValue(provider, "delegate")).isSameAs(
                Reflections.getFieldValue(shiftKeyProvider(middle), "delegate"));

        final FDate key = day(5);
        Assertions.assertThat(outer.previous(key)).isEqualTo(day(4));
        Assertions.assertThat(deepest.computeIfAbsentCalls()).isEqualTo(1);
        Assertions.assertThat(outer.previous(key)).isEqualTo(day(4));
        Assertions.assertThat(deepest.computeIfAbsentCalls()).isEqualTo(2);

        deepest.setPreviousOffsetDays(-2);
        deepest.remove(key);
        Assertions.assertThat(outer.previous(key))
                .as("nested delegation must see a new deepest predecessor without a cache clear")
                .isEqualTo(day(3));
        Assertions.assertThat(deepest.computeIfAbsentCalls()).isEqualTo(3);
    }

    @Test
    @SuppressWarnings("deprecation")
    public void delegateKindsAndThreadSafetyResolveWithoutMemoizedLinks() {
        for (final boolean nested : new boolean[] { false, true }) {
            for (final boolean threadSafe : new boolean[] { false, true }) {
                final DelegateFixture deepest = new DelegateFixture();
                final ParentFixture middle = nested ? new ParentFixture(deepest) : null;
                final IGenericHistoricalCache<FDate> immediateDelegate = nested ? middle : deepest;
                final ParentFixture parent = threadSafe ? new ThreadSafeParentFixture(immediateDelegate)
                        : new NonThreadSafeParentFixture(immediateDelegate);
                final DelegateGenericHistoricalCacheShiftKeyProvider<?> provider = shiftKeyProvider(parent);
                Assertions.assertThat(Reflections.getFieldValue(provider, "delegateCache"))
                        .as("nested=" + nested + " threadSafe=" + threadSafe)
                        .isSameAs(immediateDelegate);
                Assertions.assertThat(Reflections.getFieldValue(provider, "delegate"))
                        .as("nested unwrap must delegate to the deepest computing provider")
                        .isSameAs(nested ? Reflections.getFieldValue(shiftKeyProvider(middle), "delegate")
                                : Reflections.getFieldValue(deepest, "shiftKeyProvider"));

                final FDate key = day(5);
                Assertions.assertThat(parent.previous(key)).isEqualTo(day(4));
                Assertions.assertThat(deepest.computeIfAbsentCalls()).isEqualTo(1);
                Assertions.assertThat(parent.previous(key)).isEqualTo(day(4));
                Assertions.assertThat(deepest.computeIfAbsentCalls()).isEqualTo(2);
                Assertions.assertThat(parent.next(key)).isEqualTo(day(6));
                Assertions.assertThat(deepest.computeIfAbsentCalls()).isEqualTo(3);
                Assertions.assertThat(parent.next(key)).isEqualTo(day(6));
                Assertions.assertThat(deepest.computeIfAbsentCalls()).isEqualTo(4);

                deepest.setPreviousOffsetDays(-2);
                deepest.remove(key);
                Assertions.assertThat(parent.previous(key))
                        .as("nested=" + nested + " threadSafe=" + threadSafe)
                        .isEqualTo(day(3));
                Assertions.assertThat(deepest.computeIfAbsentCalls()).isEqualTo(5);
            }
        }
    }

    @Test
    @SuppressWarnings("deprecation")
    public void selfIdenticalPredecessorIsReturnedDirectlyWithoutMemo() {
        final DelegateFixture deepest = new DelegateFixture();
        deepest.setSelfPreviousDay(5);
        final ParentFixture parent = new ParentFixture(deepest);
        final FDate key = day(5);
        Assertions.assertThat(parent.previous(key)).isSameAs(key);
        Assertions.assertThat(deepest.computeIfAbsentCalls()).isEqualTo(1);
        Assertions.assertThat(parent.previous(key)).isSameAs(key);
        Assertions.assertThat(deepest.computeIfAbsentCalls()).isEqualTo(2);
    }

    private static FDate day(final int day) {
        return new FDate(BASE_MILLIS + day * DAY_MILLIS, 0);
    }

    private static DelegateGenericHistoricalCacheShiftKeyProvider<?> shiftKeyProvider(final AGenericHistoricalCache<?> cache) {
        final Object provider = Reflections.getFieldValue(cache, "shiftKeyProvider");
        Assertions.assertThat(provider).isInstanceOf(DelegateGenericHistoricalCacheShiftKeyProvider.class);
        return (DelegateGenericHistoricalCacheShiftKeyProvider<?>) provider;
    }

    private static class ParentFixture extends AGenericHistoricalCache<FDate> {
        ParentFixture(final IGenericHistoricalCache<FDate> delegateCache) {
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

    private static class DelegateFixture extends AGenericHistoricalCache<FDate> {
        private final AtomicInteger computeIfAbsentCalls = new AtomicInteger();
        private int nullPreviousDay = -1;
        private int nullNextDay = -1;
        private int selfPreviousDay = -1;
        private int previousOffsetDays = -1;
        private int nextOffsetDays = 1;

        DelegateFixture() {
        }

        void setNullPreviousDay(final int nullPreviousDay) {
            this.nullPreviousDay = nullPreviousDay;
        }

        void setNullNextDay(final int nullNextDay) {
            this.nullNextDay = nullNextDay;
        }

        void setSelfPreviousDay(final int selfPreviousDay) {
            this.selfPreviousDay = selfPreviousDay;
        }

        void setPreviousOffsetDays(final int previousOffsetDays) {
            this.previousOffsetDays = previousOffsetDays;
        }

        void setNextOffsetDays(final int nextOffsetDays) {
            this.nextOffsetDays = nextOffsetDays;
        }

        int computeIfAbsentCalls() {
            return computeIfAbsentCalls.intValue();
        }

        @Override
        protected IGenericHistoricalValuesMap<FDate> newValuesMap() {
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
            if (day == selfPreviousDay) {
                return key;
            }
            return key.addDays(previousOffsetDays);
        }

        @Override
        protected FDate innerCalculateNextKey(final FDate key) {
            final int day = (int) ((key.millisValue() - BASE_MILLIS) / DAY_MILLIS);
            if (day == nullNextDay) {
                return null;
            }
            return key.addDays(nextOffsetDays);
        }

        private final class CountingValuesMap extends ValuesMap {
            @Override
            public IGenericHistoricalEntry<FDate> computeIfAbsent(final FDate key,
                    final Function<FDate, IGenericHistoricalEntry<FDate>> mappingFunction) {
                computeIfAbsentCalls.incrementAndGet();
                return super.computeIfAbsent(key, mappingFunction);
            }
        }
    }

    private static final class ThreadSafeParentFixture extends ParentFixture {
        ThreadSafeParentFixture(final IGenericHistoricalCache<FDate> delegateCache) {
            super(delegateCache);
        }
    }

    private static final class NonThreadSafeParentFixture extends ParentFixture {
        NonThreadSafeParentFixture(final IGenericHistoricalCache<FDate> delegateCache) {
            super(delegateCache);
        }

        @Override
        public boolean isThreadSafe() {
            return false;
        }
    }
}
