package de.invesdwin.util.collections.loadingcache.historical.key.internal;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.loadingcache.historical.AHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.IHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.IHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.IValuesMap;
import de.invesdwin.util.concurrent.lock.ILock;
import de.invesdwin.util.lang.reflection.Reflections;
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
    public void nestedDelegateUnwrapsAndClearsMemoOnComputingDelegateClear() {
        final DelegateFixture deepest = new DelegateFixture();
        final ParentFixture middle = new ParentFixture(deepest);
        final ParentFixture outer = new ParentFixture(middle);
        final DelegateHistoricalCacheShiftKeyProvider<?> provider = shiftKeyProvider(outer);
        final Object computedDelegateCache = Reflections.getFieldValue(provider, "delegateCache");
        Assertions.assertThat(computedDelegateCache).isSameAs(middle);
        Assertions.assertThat(Reflections.getFieldValue(provider, "delegate")).isSameAs(
                Reflections.getFieldValue(shiftKeyProvider(middle), "delegate"));

        final FDate key = day(5);
        Assertions.assertThat(outer.previous(key)).isEqualTo(day(4));
        Assertions.assertThat(outer.previous(key)).isEqualTo(day(4));
        Assertions.assertThat(deepest.computeIfAbsentCalls()).isEqualTo(1);

        deepest.setPreviousOffsetDays(-2);
        deepest.clear();
        Assertions.assertThat(outer.previous(key))
                .as("clearing the computing delegate must invalidate the nested unwrap memo")
                .isEqualTo(day(3));
        Assertions.assertThat(deepest.computeIfAbsentCalls()).isEqualTo(2);

        middle.clear();
        Assertions.assertThat(outer.previous(key)).isEqualTo(day(3));
        Assertions.assertThat(deepest.computeIfAbsentCalls())
                .as("clearing the intermediate delegate cache must not invalidate the unwrap memo")
                .isEqualTo(2);

        outer.clear();
        Assertions.assertThat(outer.previous(key)).isEqualTo(day(3));
        Assertions.assertThat(deepest.computeIfAbsentCalls()).isEqualTo(3);
    }

    @Test
    public void duplicatePredecessorSelfEntryIsNotStoredInWeakMemo() {
        final DelegateFixture deepest = new DelegateFixture();
        deepest.setSelfPreviousDay(5);
        final ParentFixture parent = new ParentFixture(deepest);
        final FDate key = day(5);
        Assertions.assertThat(parent.previous(key)).isSameAs(key);
        final Map<?, ?> prevMemo = (Map<?, ?>) Reflections.getFieldValue(
                Reflections.getFieldValue(parent, "shiftKeyProvider"), "prevKeyMemo");
        Assertions.assertThat(prevMemo)
                .as("a predecessor returning the identical key must not create a weak-key self-entry")
                .isEmpty();
        Assertions.assertThat(parent.previous(key)).isSameAs(key);
        Assertions.assertThat(prevMemo).isEmpty();
    }

    @Test
    public void delegateKindsAndThreadSafetyMemoizeAndInvalidate() {
        for (final boolean nested : new boolean[] { false, true }) {
            for (final boolean threadSafe : new boolean[] { false, true }) {
                final DelegateFixture deepest = new DelegateFixture();
                final ParentFixture middle = nested ? new ParentFixture(deepest) : null;
                final IHistoricalCache<FDate> immediateDelegate = nested ? middle : deepest;
                final ParentFixture parent = threadSafe ? new ThreadSafeParentFixture(immediateDelegate)
                        : new NonThreadSafeParentFixture(immediateDelegate);
                final DelegateHistoricalCacheShiftKeyProvider<?> provider = shiftKeyProvider(parent);
                Assertions.assertThat(Reflections.getFieldValue(provider, "delegateCache"))
                        .as("nested=" + nested + " threadSafe=" + threadSafe)
                        .isSameAs(immediateDelegate);
                Assertions.assertThat(Reflections.getFieldValue(provider, "delegate"))
                        .as("nested unwrap must delegate to the deepest computing provider")
                        .isSameAs(nested ? Reflections.getFieldValue(shiftKeyProvider(middle), "delegate")
                                : Reflections.getFieldValue(deepest, "shiftKeyProvider"));
                final ILock prevLock = (ILock) Reflections.getFieldValue(provider, "prevKeyMemoLock");
                final ILock nextLock = (ILock) Reflections.getFieldValue(provider, "nextKeyMemoLock");
                Assertions.assertThat(prevLock.isDisabled()).as("nested=" + nested + " threadSafe=" + threadSafe)
                        .isEqualTo(!threadSafe);
                Assertions.assertThat(nextLock.isDisabled()).as("nested=" + nested + " threadSafe=" + threadSafe)
                        .isEqualTo(!threadSafe);

                final FDate key = day(5);
                Assertions.assertThat(parent.previous(key)).isEqualTo(day(4));
                Assertions.assertThat(parent.previous(key)).isEqualTo(day(4));
                Assertions.assertThat(deepest.computeIfAbsentCalls()).isEqualTo(1);
                Assertions.assertThat(parent.next(key)).isEqualTo(day(6));
                Assertions.assertThat(parent.next(key)).isEqualTo(day(6));
                Assertions.assertThat(deepest.computeIfAbsentCalls()).isEqualTo(2);

                deepest.clear();
                Assertions.assertThat(parent.previous(key)).isEqualTo(day(4));
                Assertions.assertThat(deepest.computeIfAbsentCalls()).isEqualTo(3);
                parent.clear();
                Assertions.assertThat(parent.previous(key)).isEqualTo(day(4));
                Assertions.assertThat(deepest.computeIfAbsentCalls()).isEqualTo(4);
            }
        }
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

    private static DelegateHistoricalCacheShiftKeyProvider<?> shiftKeyProvider(final AHistoricalCache<?> cache) {
        final Object provider = Reflections.getFieldValue(cache, "shiftKeyProvider");
        Assertions.assertThat(provider).isInstanceOf(DelegateHistoricalCacheShiftKeyProvider.class);
        return (DelegateHistoricalCacheShiftKeyProvider<?>) provider;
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
        private int selfPreviousDay = -1;
        private int previousOffsetDays = -1;

        DelegateFixture() {
        }

        void setNullPreviousDay(final int nullPreviousDay) {
            this.nullPreviousDay = nullPreviousDay;
        }

        void setSelfPreviousDay(final int selfPreviousDay) {
            this.selfPreviousDay = selfPreviousDay;
        }

        void setPreviousOffsetDays(final int previousOffsetDays) {
            this.previousOffsetDays = previousOffsetDays;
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
            if (day == selfPreviousDay) {
                return key;
            }
            return key.addDays(previousOffsetDays);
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

    private static final class ThreadSafeParentFixture extends ParentFixture {
        ThreadSafeParentFixture(final IHistoricalCache<FDate> delegateCache) {
            super(delegateCache);
        }
    }

    private static final class NonThreadSafeParentFixture extends ParentFixture {
        NonThreadSafeParentFixture(final IHistoricalCache<FDate> delegateCache) {
            super(delegateCache);
        }

        @Override
        public boolean isThreadSafe() {
            return false;
        }
    }
}
