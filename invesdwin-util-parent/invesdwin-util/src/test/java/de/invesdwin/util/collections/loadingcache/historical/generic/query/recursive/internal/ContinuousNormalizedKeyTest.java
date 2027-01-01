package de.invesdwin.util.collections.loadingcache.historical.generic.query.recursive.internal;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.loadingcache.historical.generic.AGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.ImmutableGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalValuesMap;
import de.invesdwin.util.collections.loadingcache.historical.generic.IndexedGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.APullingGenericHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.IGenericHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.error.ResetCacheRuntimeException;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.recursive.IGenericRecursiveHistoricalCacheQuery;
import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDateBuilder;
import de.invesdwin.util.time.date.IFDateProvider;

//CHECKSTYLE:OFF
@NotThreadSafe
public class ContinuousNormalizedKeyTest {
    //CHECKSTYLE:ON

    private static final long DAY_MILLIS = 24L * 60L * 60L * 1000L;
    private static final long BASE_MILLIS = FDateBuilder.newDate(2000, 1, 1).millisValue();
    private static final double INITIAL_VALUE = 12D;

    @Test
    public void adjustedParentEntryKeySkipsResolutionAndMatchesRawParity() {
        final ContinuousFixture fast = new ContinuousFixture(day(110), -1);
        final FDate fastPreviousKey = fast.adjustedKey(day(99));
        fast.putLazyEntry(fastPreviousKey);
        final RecValue fastResult = fast.recursive().getPreviousValue(day(101), fastPreviousKey);
        final int fastResolutions = fast.getValuesMapGetCount(day(99));

        final ContinuousFixture slow = new ContinuousFixture(day(110), -1);
        slow.putLazyEntry(day(99));
        final RecValue slowResult = slow.recursive().getPreviousValue(day(101), day(99));
        final int slowResolutions = slow.getValuesMapGetCount(day(99));

        Assertions.assertThat(slowResolutions).isEqualTo(fastResolutions + 1);
        Assertions.assertThat(fastResult.value).isEqualTo(slowResult.value);
        Assertions.assertThat(fastResult.key).isEqualTo(slowResult.key);
    }

    @Test
    public void rawIfPresentAbsentKeyDoesNotLoadParent() {
        final ContinuousFixture fixture = new ContinuousFixture(day(110), -1);
        Assertions.assertThat(fixture.recursive().getPreviousValueIfPresent(day(105), day(102))).isNull();
        Assertions.assertThat(fixture.getLoadValueCount())
                .as("absent raw IfPresent must not load a parent value")
                .isZero();
        Assertions.assertThat(fixture.getValuesMapGetCount(day(102)))
                .as("absent raw IfPresent must not resolve through the aligned parent query")
                .isZero();
    }

    @Test
    public void rawIfPresentWeekendMappedKeyDoesNotReturnCachedFriday() {
        final ContinuousFixture fixture = new ContinuousFixture(day(110), 6, 5);
        fixture.putValueEntry(5);
        Assertions.assertThat(fixture.recursive().getPreviousValueIfPresent(day(7), day(6)))
                .as("raw weekend key must not resolve or return the cached Friday entry")
                .isNull();
        Assertions.assertThat(fixture.getLoadValueCount()).isZero();
        Assertions.assertThat(fixture.getValuesMapGetCount(day(5))).isZero();
        final RecValue parity = fixture.recursive().getPreviousValue(day(7), day(6));
        Assertions.assertThat(parity).isNotNull();
        Assertions.assertThat(parity.key).isEqualTo(day(5));
    }

    @Test
    public void lateShiftDelegateForcesParentKeyResolutionWithParity() {
        final ContinuousFixture fast = new ContinuousFixture(day(110), -1);
        final FDate fastPreviousKey = fast.adjustedKey(day(99));
        fast.putLazyEntry(fastPreviousKey);
        final AGenericContinuousRecursiveHistoricalCacheQuery<RecValue> query = fast.recursive();
        final CountingDelegateCache delegate = new CountingDelegateCache();
        fast.attachDelegate(delegate);
        final RecValue fastResult = query.getPreviousValue(day(101), fastPreviousKey);
        Assertions.assertThat(delegate.getLoadValueCalls())
                .as("late-attached shift delegate interceptor must resolve the recursion key")
                .isGreaterThan(0);

        final ContinuousFixture slow = new ContinuousFixture(day(110), -1);
        slow.putLazyEntry(day(99));
        final IGenericRecursiveHistoricalCacheQuery<RecValue> slowQuery = slow.recursive();
        final CountingDelegateCache slowDelegate = new CountingDelegateCache();
        slow.attachDelegate(slowDelegate);
        final RecValue slowResult = slowQuery.getPreviousValue(day(101), day(99));
        Assertions.assertThat(fastResult).isNotNull();
        Assertions.assertThat(fastResult.value).isEqualTo(slowResult.value);
        Assertions.assertThat(fastResult.key).isEqualTo(slowResult.key);
    }

    @Test
    public void recursiveProviderAlreadyAdjustingShortcutMatchesRawParity() {
        final ContinuousFixture fast = new ContinuousFixture(true);
        final RecursiveFixtureProvider fastProvider = new RecursiveFixtureProvider(fast);
        fastProvider.setBound(day(100));
        fastProvider.setForcedAlreadyAdjusting(true);
        fast.installAdjustProvider(fastProvider);
        final FDate fastPreviousKey = fast.adjustedKey(day(105));
        fast.putLazyEntry(fastPreviousKey);
        final int fastResolutions = fast.getValuesMapGetCount(day(105));
        final RecValue fastResult = fast.recursive().getPreviousValue(day(106), fastPreviousKey);

        final ContinuousFixture slow = new ContinuousFixture(true);
        final RecursiveFixtureProvider slowProvider = new RecursiveFixtureProvider(slow);
        slowProvider.setBound(day(100));
        slowProvider.setForcedAlreadyAdjusting(true);
        slow.installAdjustProvider(slowProvider);
        slow.putLazyEntry(day(105));
        final RecValue slowResult = slow.recursive().getPreviousValue(day(106), day(105));
        final int slowResolutions = slow.getValuesMapGetCount(day(105));

        Assertions.assertThat(slowResolutions).isGreaterThan(fastResolutions);
        Assertions.assertThat(fastResult).isNotNull();
        Assertions.assertThat(fastResult.value).isEqualTo(slowResult.value);
        Assertions.assertThat(fastResult.key).isEqualTo(slowResult.key);
    }

    @Test
    public void recursiveProviderPreviousHighestBandMatchesRawParity() {
        assertPreviousHighestBandParity(day(100), day(100));
        assertPreviousHighestBandParity(day(105), day(100));
    }

    private static void assertPreviousHighestBandParity(final FDate previousKey, final FDate expectedResolvedKey) {
        final ContinuousFixture fast = new ContinuousFixture(true);
        final RecursiveFixtureProvider fastProvider = new RecursiveFixtureProvider(fast);
        fastProvider.setBound(day(100));
        Assertions.assertThat(fastProvider.getHighestAllowedKey(true)).isEqualTo(day(100));
        fastProvider.setBound(day(110));
        Assertions.assertThat(fastProvider.getHighestAllowedKey(true)).isEqualTo(day(110));
        Assertions.assertThat(fastProvider.getPreviousHighestAllowedKey()).isEqualTo(day(100));
        fast.installAdjustProvider(fastProvider);
        final FDate fastPreviousKey = fast.adjustedKey(previousKey);
        fast.putLazyEntry(fastPreviousKey);
        final RecValue fastResult = fast.recursive().getPreviousValue(day(106), fastPreviousKey);

        final ContinuousFixture slow = new ContinuousFixture(true);
        final RecursiveFixtureProvider slowProvider = new RecursiveFixtureProvider(slow);
        slowProvider.setBound(day(100));
        Assertions.assertThat(slowProvider.getHighestAllowedKey(true)).isEqualTo(day(100));
        slowProvider.setBound(day(110));
        Assertions.assertThat(slowProvider.getHighestAllowedKey(true)).isEqualTo(day(110));
        slow.installAdjustProvider(slowProvider);
        slow.putLazyEntry(previousKey);
        final RecValue slowResult = slow.recursive().getPreviousValue(day(106), previousKey);

        Assertions.assertThat(fastResult).isNotNull();
        Assertions.assertThat(fastResult.key).isEqualTo(expectedResolvedKey);
        Assertions.assertThat(fastResult.value).isEqualTo(slowResult.value);
        Assertions.assertThat(fastResult.key).isEqualTo(slowResult.key);
        Assertions.assertThat(fastProvider.getResolveAdjustKeyInvocations()).isZero();
    }

    @Test
    public void weekendRawKeyStillResolvesAndMatchesAdjustedParity() {
        final ContinuousFixture fast = new ContinuousFixture(day(110), 6, 5);
        final FDate adjustedFriday = fast.adjustedKey(day(5));
        fast.putLazyEntry(adjustedFriday);
        final RecValue fastResult = fast.recursive().getPreviousValue(day(7), adjustedFriday);
        final int fastResolutions = fast.getValuesMapGetCount(day(5));

        final ContinuousFixture slow = new ContinuousFixture(day(110), 6, 5);
        slow.putLazyEntry(day(5));
        final RecValue slowResult = slow.recursive().getPreviousValue(day(7), day(6));
        final int slowResolutions = slow.getValuesMapGetCount(day(5));

        Assertions.assertThat(slowResolutions).isEqualTo(fastResolutions + 1);
        Assertions.assertThat(slowResult.value).isEqualTo(fastResult.value);
        Assertions.assertThat(slowResult.key).isEqualTo(day(5));
    }

    @Test
    public void highestAllowedClampIsNotBypassedByFastPath() {
        final ContinuousFixture clamped = new ContinuousFixture(day(100), -1);
        final FDate tooHigh = clamped.adjustedKey(day(105));
        clamped.putLazyEntry(tooHigh);
        clamped.putLazyEntry(day(100));
        final RecValue clampedResult = clamped.recursive().getPreviousValue(day(106), tooHigh);
        final int clampedResolutions = clamped.getValuesMapGetCount(day(100));

        final ContinuousFixture control = new ContinuousFixture(day(100), -1);
        control.putLazyEntry(day(100));
        final RecValue controlResult = control.recursive().getPreviousValue(day(106),
                control.adjustedKey(day(100)));

        Assertions.assertThat(clampedResult.value).isEqualTo(controlResult.value);
        Assertions.assertThat(clampedResult.key).isEqualTo(day(100));
        Assertions.assertThat(clampedResolutions).isGreaterThan(0);
    }

    @Test
    public void resetRecoveryReResolvesWeekendKeyAfterParentClear() {
        final ContinuousFixture fixture = new ContinuousFixture(day(110), 6, 5, 4);
        fixture.putLazyEntry(day(5));
        fixture.armRuntimeResetAtDay(4);
        final RecValue result = fixture.recursive().getPreviousValue(day(7), day(6));
        Assertions.assertThat(result.key).isEqualTo(day(4));
        Assertions.assertThat(fixture.getPostClearDay6AdjustCalls()).isEqualTo(2);
        Assertions.assertThat(fixture.getRecoveryClearCount()).isEqualTo(2);
        Assertions.assertThat(fixture.getResetInvocations()).isEqualTo(2);
    }

    private static FDate day(final int day) {
        return new FDate(BASE_MILLIS + day * DAY_MILLIS, 0);
    }

    private static int dayIndex(final FDate key) {
        return (int) ((key.millisValue() - BASE_MILLIS) / DAY_MILLIS);
    }

    private static double price(final int day) {
        return 100D + day;
    }

    private static final class RecValue {
        private final FDate key;
        private final double value;

        RecValue(final FDate key, final double value) {
            this.key = key;
            this.value = value;
        }
    }

    private static class ContinuousFixture extends AGenericHistoricalCache<RecValue> {
        private final WeekendProvider provider;
        private IGenericHistoricalCacheAdjustKeyProvider installedAdjustProvider;
        private final Map<FDate, AtomicInteger> valuesMapGets = ILockCollectionFactory.getInstance(false).newMap();
        private AGenericContinuousRecursiveHistoricalCacheQuery<RecValue> recursiveQuery;
        private int armedRuntimeResetDay = -1;
        private int recoveryClearCount;
        private int weekendAfterClearDay = -1;
        private int loadValueCount;
        private int resetInvocations;

        ContinuousFixture(final FDate bound, final int weekendFromDay) {
            this(bound, weekendFromDay, -1, -1);
        }

        ContinuousFixture(final FDate bound, final int weekendFromDay, final int weekendToDay) {
            this(bound, weekendFromDay, weekendToDay, -1);
        }

        ContinuousFixture(final FDate bound, final int weekendFromDay, final int weekendToDay,
                final int weekendAfterClearDay) {
            this.weekendAfterClearDay = weekendAfterClearDay;
            this.provider = new WeekendProvider(this, bound, weekendFromDay, weekendToDay);
            this.installedAdjustProvider = provider;
            setAdjustKeyProvider(provider);
        }

        ContinuousFixture(final boolean deferredProvider) {
            this.weekendAfterClearDay = -1;
            this.provider = null;
            this.installedAdjustProvider = null;
        }

        void installAdjustProvider(final IGenericHistoricalCacheAdjustKeyProvider adjustProvider) {
            Assertions.checkTrue(installedAdjustProvider == null);
            setAdjustKeyProvider(adjustProvider);
            installedAdjustProvider = adjustProvider;
        }

        void attachDelegate(final IGenericHistoricalCache<RecValue> delegateCache) {
            setShiftKeyDelegate(delegateCache, true);
        }

        FDate adjustedKey(final FDate key) {
            return installedAdjustProvider.newAlreadyAdjustedKey(key);
        }

        void putLazyEntry(final FDate key) {
            getValuesMap().putDirectly(key, new IndexedGenericHistoricalEntry<RecValue>(internalMethods, key));
        }

        void putValueEntry(final int day) {
            final FDate key = day(day);
            getValuesMap().put(key, ImmutableGenericHistoricalEntry.of(key, new RecValue(key, price(day))));
        }

        int getLoadValueCount() {
            return loadValueCount;
        }

        int getResetInvocations() {
            return resetInvocations;
        }

        void armRuntimeResetAtDay(final int day) {
            this.armedRuntimeResetDay = day;
        }

        int getRecoveryClearCount() {
            return recoveryClearCount;
        }

        int getPostClearDay6AdjustCalls() {
            return provider == null ? 0 : provider.getPostClearDay6AdjustCalls();
        }

        AGenericContinuousRecursiveHistoricalCacheQuery<RecValue> recursive() {
            if (recursiveQuery == null) {
                recursiveQuery = new AGenericContinuousRecursiveHistoricalCacheQuery<RecValue>(this, 3) {
                    @Override
                    protected RecValue getInitialValue(final FDate previousKey) {
                        return new RecValue(previousKey, INITIAL_VALUE);
                    }

                    @Override
                    protected void resetForRetry() {
                        resetInvocations++;
                        super.resetForRetry();
                    }
                };
            }
            return recursiveQuery;
        }

        int getValuesMapGetCount(final FDate key) {
            final AtomicInteger count = valuesMapGets.get(key);
            return count == null ? 0 : count.intValue();
        }

        @Override
        protected IGenericHistoricalValuesMap<RecValue> newValuesMap() {
            return new CountingValuesMap();
        }

        @Override
        protected IEvaluateGenericFDate<RecValue> newLoadValue() {
            return this::loadValue;
        }

        private RecValue loadValue(final IFDateProvider keyProvider) {
            loadValueCount++;
            final FDate key = keyProvider.asFDate();
            final int day = dayIndex(key);
            if (day < 0) {
                return new RecValue(key, INITIAL_VALUE);
            } else if (day == 0) {
                return new RecValue(key, price(day));
            }
            if (armedRuntimeResetDay == day) {
                armedRuntimeResetDay = -1;
                throw new ResetCacheRuntimeException("injected resolution reset");
            }
            final RecValue previous = recursiveQuery.getPreviousValue(key, day(day - 1));
            final double previousValue = previous == null ? INITIAL_VALUE : previous.value;
            return new RecValue(key, price(day) + previousValue);
        }

        @Override
        protected FDate innerExtractKey(final RecValue value) {
            return value.key;
        }

        @Override
        protected FDate innerCalculatePreviousKey(final FDate key) {
            return key.addDays(-1);
        }

        @Override
        protected FDate innerCalculateNextKey(final FDate key) {
            return key.addDays(1);
        }

        @Override
        public void clear() {
            super.clear();
            if (weekendAfterClearDay >= 0 && provider != null) {
                provider.setWeekendToDay(weekendAfterClearDay);
                weekendAfterClearDay = -1;
                provider.startPostClearCount();
            }
            recoveryClearCount++;
        }

        private final class CountingValuesMap extends ValuesMap {
            @Override
            public IGenericHistoricalEntry<RecValue> get(final FDate key) {
                AtomicInteger count = valuesMapGets.get(key);
                if (count == null) {
                    count = new AtomicInteger();
                    valuesMapGets.put(key, count);
                }
                count.incrementAndGet();
                return super.get(key);
            }
        }
    }

    private static final class WeekendProvider
            extends de.invesdwin.util.collections.loadingcache.historical.generic.key.internal.ANonRecursivePullingGenericHistoricalCacheAdjustKeyProvider {
        private final FDate bound;
        private int weekendDay = -1;
        private int weekendToDay = -1;
        private boolean countPostClearDay6;
        private int postClearDay6AdjustCalls;

        WeekendProvider(final AGenericHistoricalCache<?> parent, final FDate bound, final int weekendFromDay,
                final int weekendToDay) {
            super(parent);
            this.bound = bound;
            this.weekendDay = weekendFromDay;
            this.weekendToDay = weekendToDay;
        }

        void setWeekendToDay(final int weekendToDay) {
            this.weekendToDay = weekendToDay;
        }

        void startPostClearCount() {
            countPostClearDay6 = true;
        }

        int getPostClearDay6AdjustCalls() {
            return postClearDay6AdjustCalls;
        }

        @Override
        protected FDate innerGetHighestAllowedKey() {
            return bound;
        }

        @Override
        public FDate adjustKey(final FDate key) {
            if (countPostClearDay6 && key != null && dayIndex(key) == 6) {
                postClearDay6AdjustCalls++;
            }
            if (key != null && weekendDay >= 0 && weekendToDay >= 0 && dayIndex(key) == weekendDay) {
                return super.adjustKey(day(weekendToDay));
            }
            return super.adjustKey(key);
        }

        @Override
        public void clear() {
            // The fixture keeps the bound; parent.clear() clears the fixture's value map directly.
        }
    }

    private static final class RecursiveFixtureProvider extends APullingGenericHistoricalCacheAdjustKeyProvider {
        private FDate bound;
        private boolean forcedAlreadyAdjusting;
        private int adjustKeyInvocations;
        private int resolveAdjustKeyInvocations;

        RecursiveFixtureProvider(final AGenericHistoricalCache<?> parent) {
            super(parent);
        }

        void setBound(final FDate bound) {
            this.bound = bound;
        }

        void setForcedAlreadyAdjusting(final boolean forcedAlreadyAdjusting) {
            this.forcedAlreadyAdjusting = forcedAlreadyAdjusting;
        }

        int getAdjustKeyInvocations() {
            return adjustKeyInvocations;
        }

        int getResolveAdjustKeyInvocations() {
            return resolveAdjustKeyInvocations;
        }

        @Override
        public FDate adjustKey(final FDate key) {
            adjustKeyInvocations++;
            final StackTraceElement[] stackTrace = Thread.currentThread().getStackTrace();
            for (final StackTraceElement frame : stackTrace) {
                if ("resolveRecursionPreviousKey".equals(frame.getMethodName())
                        && frame.getClassName().endsWith("AGenericContinuousRecursiveHistoricalCacheQuery")) {
                    resolveAdjustKeyInvocations++;
                    break;
                }
            }
            return super.adjustKey(key);
        }

        @Override
        public boolean isAlreadyAdjustingKey() {
            return forcedAlreadyAdjusting || super.isAlreadyAdjustingKey();
        }

        @Override
        protected boolean isPullingRecursive() {
            return true;
        }

        @Override
        protected FDate innerGetHighestAllowedKey() {
            return bound;
        }
    }

    private static final class CountingDelegateCache extends AGenericHistoricalCache<RecValue> {
        private int loadValueCalls;

        int getLoadValueCalls() {
            return loadValueCalls;
        }

        @Override
        protected IEvaluateGenericFDate<RecValue> newLoadValue() {
            return pKey -> {
                loadValueCalls++;
                final FDate key = pKey.asFDate();
                return new RecValue(key, price(dayIndex(key)));
            };
        }

        @Override
        protected FDate innerExtractKey(final RecValue value) {
            return value.key;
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
