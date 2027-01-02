package de.invesdwin.util.collections.loadingcache.historical.generic;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.error.ResetCacheRuntimeException;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.recursive.AGenericRecursiveHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.recursive.IGenericRecursiveHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.recursive.AGenericContinuousRecursiveHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.recursive.AGenericUnstableRecursiveHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.map.EvictionMapLoadingCache;
import de.invesdwin.util.collections.loadingcache.map.SynchronizedEvictionMapLoadingCache;
import de.invesdwin.util.lang.reflection.Reflections;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDateBuilder;
import de.invesdwin.util.time.date.IFDateProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.error.ResetCacheException;

//CHECKSTYLE:OFF
@NotThreadSafe
public class RecursiveResetFallbackTest {
    //CHECKSTYLE:ON

    private static final long DAY_MILLIS = 24L * 60L * 60L * 1000L;
    private static final long BASE_MILLIS = FDateBuilder.newDate(2000, 1, 1).millisValue();
    private static final long INITIAL_VALUE = 12L;

    @Test
    public void scratchLossDuringRecursionRecoversByResetAndRetry() {
        for (final boolean continuous : new boolean[] { false, true }) {
            final int recursionCount = 3;
            final int unstableRecursionCount = 2;
            final int faultDay = 98;
            final RecursiveProbeParent parent = new RecursiveProbeParent(recursionCount, unstableRecursionCount,
                    continuous);
            parent.prefillTimeline(110);
            parent.armScratchLoss(faultDay);
            final RecValue result = parent.computeAt(day(100));
            final double expected = continuous ? price(100) + price(99) + INITIAL_VALUE
                    : INITIAL_VALUE + sumPrices(95, 100);
            Assertions.assertThat(result.value).as("continuous=" + continuous).isEqualTo(expected);
            Assertions.assertThat(parent.getResetCount()).as("continuous=" + continuous).isEqualTo(1);
            Assertions.assertThat(parent.isManualClearObserved()).as("continuous=" + continuous).isTrue();
        }
    }

    @Test
    public void previousKeyAfterKeyFailsFastWithoutResetRetry() {
        for (final boolean continuous : new boolean[] { false, true }) {
            final RecursiveProbeParent parent = new RecursiveProbeParent(3, 2, continuous);
            try {
                parent.recursiveQuery().getPreviousValue(day(2), day(3));
                Assertions.fail("previousKey after key should fail immediately");
            } catch (final IllegalArgumentException e) {
                Assertions.assertThat(e.getMessage()).contains("cannot be after key");
            }
            Assertions.assertThat(parent.getResetCount()).isZero();
        }
    }

    @Test
    public void cachedPreviousKeyAfterKeyFailsFastWithoutResetLookup() {
        for (final boolean continuous : new boolean[] { false, true }) {
            final RecursiveProbeParent parent = new RecursiveProbeParent(3, 2, continuous);
            parent.prefillTimeline(5);
            try {
                parent.recursiveQuery().getPreviousValue(day(2), day(3));
                Assertions.fail("cached previousKey after key should fail immediately");
            } catch (final IllegalArgumentException e) {
                Assertions.assertThat(e.getMessage()).contains("cannot be after key");
            }
            Assertions.assertThat(parent.getResetCount()).isZero();
        }
    }

    @Test
    public void unrelatedFailureInRecoveryRetryPropagatesInsteadOfRetrying() {
        for (int mode = 0; mode < 4; mode++) {
            final String label = modeLabel(mode);
            final RecursiveProbeParent parent = newModeParent(mode);
            if (!parent.isContinuous()) {
                parent.prefillTimeline(110);
            }
            parent.armScratchLoss(98);
            parent.armUnrelatedRecoveryFailure();
            try {
                parent.computeAt(day(100));
                Assertions.fail(label + ": unrelated recovery failure should propagate");
            } catch (final Throwable e) {
                Throwable root = e;
                while (root.getCause() != null) {
                    root = root.getCause();
                }
                Assertions.assertThat(root).as(label).isInstanceOf(IllegalStateException.class);
                Assertions.assertThat(root.getMessage()).as(label)
                        .isEqualTo("injected unrelated recovery failure");
            }
            Assertions.assertThat(parent.getResetCount()).as(label).isEqualTo(1);
        }
    }

    @Test
    public void recursiveWrapperDelegateSelectionAndForwarding() {
        final RecursiveProbeParent continuousParent = new RecursiveProbeParent(3, true, null);
        continuousParent.prefillTimeline(110);
        final IGenericRecursiveHistoricalCacheQuery<RecValue> continuousQuery = continuousParent.recursiveQuery();
        Assertions.assertThat(continuousQuery.getUnstableRecursionCount()).isNull();
        Assertions.assertThat(continuousQuery.getRecursionCount()).isEqualTo(100);
        Assertions.assertThat(continuousQuery.getPreviousValueIfPresent(day(100), day(99)).value).isZero();
        Assertions.assertThat(continuousQuery.getPreviousValue(day(100), day(99)).value).isZero();
        Assertions.assertThat(continuousQuery.getKey(day(99))).isEqualTo(day(99));

        final RecursiveProbeParent unstableParent = new RecursiveProbeParent(3, true, 2);
        unstableParent.prefillTimeline(110);
        final IGenericRecursiveHistoricalCacheQuery<RecValue> unstableQuery = unstableParent.recursiveQuery();
        Assertions.assertThat(unstableQuery.getUnstableRecursionCount()).isEqualTo(2);
        Assertions.assertThat(unstableQuery.getRecursionCount()).isEqualTo(3);
        Assertions.assertThat(unstableQuery.getPreviousValueIfPresent(day(100), day(99))).isNull();
        Assertions.assertThat(unstableQuery.getPreviousValue(day(100), day(99))).isNotNull();
    }

    @Test
    public void recursiveWrapperValidationRejectsPreviousKeyAfterKeyWithoutReset() {
        for (int mode = 2; mode < 4; mode++) {
            final String label = modeLabel(mode);
            final RecursiveProbeParent parent = newModeParent(mode);
            try {
                parent.recursiveQuery().getPreviousValue(day(2), day(3));
                Assertions.fail(label + ": previousKey after key should fail fast");
            } catch (final IllegalArgumentException e) {
                Assertions.assertThat(e.getMessage()).as(label).contains("cannot be after key");
            }
            try {
                parent.recursiveQuery().getPreviousValueIfPresent(day(2), day(3));
                Assertions.fail(label + ": previousKey after key should fail fast for IfPresent");
            } catch (final IllegalArgumentException e) {
                Assertions.assertThat(e.getMessage()).as(label).contains("cannot be after key");
            }
            Assertions.assertThat(parent.getResetCount()).as(label).isZero();
            Assertions.assertThat(parent.getRecoveryClearCount()).as(label).isZero();
        }
        try {
            newModeParent(0).recursiveQuery().getPreviousValueIfPresent(day(2), day(3));
            Assertions.fail("direct unstable IfPresent previousKey after key should fail fast");
        } catch (final IllegalArgumentException e) {
            Assertions.assertThat(e.getMessage()).contains("cannot be after key");
        }
        try {
            newModeParent(1).recursiveQuery().getPreviousValueIfPresent(day(2), day(3));
            Assertions.fail("direct continuous IfPresent previousKey after key should fail fast");
        } catch (final IllegalArgumentException e) {
            Assertions.assertThat(e.getMessage()).contains("cannot be after key");
        }
    }

    @Test
    public void recursiveWrapperContinuousResetFallbackClearsParentAndRetries() {
        final RecursiveProbeParent parent = new RecursiveProbeParent(3, true, null);
        parent.armRuntimeResetAtDay(3);
        final RecValue result = parent.computeAt(day(4));
        Assertions.assertThat(result.value).isEqualTo(price(4) + price(3) + INITIAL_VALUE);
        Assertions.assertThat(parent.getRecoveryClearCount()).isEqualTo(1);
    }

    @Test
    public void recursiveWrapperUnstableResetFallbackClearsParentAndRetries() {
        final RecursiveProbeParent parent = new RecursiveProbeParent(3, true, 2);
        parent.prefillTimeline(110);
        parent.armRuntimeResetAtDay(95);
        final RecValue result = parent.recursiveQuery().getPreviousValue(day(100), day(99));
        Assertions.assertThat(result).isNotNull();
        Assertions.assertThat(parent.getRecoveryClearCount()).isGreaterThanOrEqualTo(1);
    }

    @Test
    public void recursiveWrapperClearForwardsToUnstableDelegateCache() {
        final RecursiveProbeParent parent = new RecursiveProbeParent(3, true, 2);
        parent.prefillTimeline(110);
        final IGenericRecursiveHistoricalCacheQuery<RecValue> query = parent.recursiveQuery();
        final RecValue first = query.getPreviousValue(day(100), day(99));
        Assertions.assertThat(first).isNotNull();
        final int loadsAfterFirst = parent.getLoadCount();
        Assertions.assertThat(query.getPreviousValue(day(100), day(99))).isNotNull();
        Assertions.assertThat(parent.getLoadCount()).isEqualTo(loadsAfterFirst);
        query.clear();
        Assertions.assertThat(query.getPreviousValue(day(100), day(99))).isNotNull();
        Assertions.assertThat(parent.getLoadCount()).isGreaterThan(loadsAfterFirst);
    }

    @Test
    public void continuousColdRecursionHandlesUnsetRecursionWindow() {
        final RecursiveProbeParent parent = new RecursiveProbeParent(3, 2, true);
        final RecValue result = parent.computeAt(day(4));
        Assertions.assertThat(result).isNotNull();
        Assertions.assertThat(parent.getResetCount()).isZero();
    }

    @Test
    public void recursiveWrapperClearForwardsToContinuousDelegateCache() {
        final RecursiveProbeParent parent = new RecursiveProbeParent(3, true, null);
        parent.putValueEntry(0);
        parent.putLazyNullEntry(3);
        parent.setNullRecursiveResult(true);
        parent.setUseInitialValueInsteadOfFullRecursion(true);
        parent.armInitialResetOnce();
        final IGenericRecursiveHistoricalCacheQuery<RecValue> query = parent.recursiveQuery();
        final RecValue first = query.getPreviousValue(day(4), day(3));
        Assertions.assertThat(first).isNull();
        Assertions.assertThat(parent.getResetCount()).isEqualTo(1);
        final int initialAfterFirst = parent.getInitialValueCallCount();
        Assertions.assertThat(query.getPreviousValue(day(4), day(3))).isNull();
        Assertions.assertThat(parent.getInitialValueCallCount())
                .as("cached null must not re-evaluate the initial value")
                .isEqualTo(initialAfterFirst);
        query.clear();
        Assertions.assertThat(parent.getResetCount()).as("clear must reset the internal reset ordinal").isZero();
        Assertions.assertThat(query.getPreviousValue(day(4), day(3))).isNull();
        Assertions.assertThat(parent.getInitialValueCallCount())
                .as("delegate clear must discard the cached null sentinel")
                .isGreaterThan(initialAfterFirst);
    }

    @Test
    public void nullResultsRoundTripAfterInitialResetAndReuseScratch() {
        for (int mode = 0; mode < 4; mode++) {
            final String label = modeLabel(mode);
            final RecursiveProbeParent parent = newModeParent(mode);
            parent.setNullRecursiveResult(true);
            parent.setFlatLoadValue(true);
            parent.setUseInitialValueInsteadOfFullRecursion(true);
            parent.putValueEntry(0);
            parent.putLazyNullEntry(3);
            parent.armInitialResetOnce();
            final IGenericRecursiveHistoricalCacheQuery<RecValue> query = parent.recursiveQuery();
            final RecValue first = query.getPreviousValue(day(4), day(3));
            Assertions.assertThat(first).as(label + ": typed null after reset retry").isNull();
            Assertions.assertThat(parent.getResetCount()).as(label).isEqualTo(1);
            Assertions.assertThat(parent.getSleepCount()).as(label + ": first catch retry succeeds without outer sleep").isZero();
            final int loadsAfterFirst = parent.getLoadCount();
            final RecValue second = query.getPreviousValue(day(4), day(3));
            Assertions.assertThat(second).as(label + ": cached null lookup").isNull();
            Assertions.assertThat(parent.getLoadCount()).as(label + ": cached null must not reload").isEqualTo(loadsAfterFirst);
            final RecValue absent = query.getPreviousValue(day(8), day(7));
            Assertions.assertThat(absent).as(label + ": absent previous key still computes").isNull();
            Assertions.assertThat(parent.getLoadCount()).as(label + ": absent previous key is not cached").isGreaterThan(loadsAfterFirst);
        }
    }

    @Test
    public void secondResetInsidePostClearRetryCountsAndClearsScratch() {
        for (int mode = 0; mode < 2; mode++) {
            final String label = modeLabel(mode);
            final RecursiveProbeParent parent = newModeParent(mode);
            parent.setFlatLoadValue(true);
            parent.setUseInitialValueInsteadOfFullRecursion(true);
            parent.armInitialResets(2);
            final RecValue result = parent.recursiveQuery().getPreviousValue(day(4), day(3));
            Assertions.assertThat(result).as(label).isNotNull();
            Assertions.assertThat(result.value).as(label + ": partial scratch discarded").isEqualTo(INITIAL_VALUE);
            Assertions.assertThat(parent.getResetCount()).as(label + ": both reset signals counted").isEqualTo(2);
            Assertions.assertThat(parent.getSleepCount()).as(label + ": one outer retry sleep").isEqualTo(1);
        }
    }

    @Test
    public void persistentResetExhaustsMaxTriesDeterministically() {
        for (int mode = 0; mode < 2; mode++) {
            final String label = modeLabel(mode);
            final RecursiveProbeParent parent = newModeParent(mode);
            parent.setFlatLoadValue(true);
            parent.setUseInitialValueInsteadOfFullRecursion(true);
            parent.armPersistentInitialReset();
            try {
                parent.recursiveQuery().getPreviousValue(day(4), day(3));
                Assertions.fail(label + ": persistent reset must exhaust MAX_TRIES");
            } catch (final RuntimeException e) {
                Assertions.assertThat(e.getMessage()).as(label).contains("Unable to recover after 11 tries");
                Assertions.assertThat(e.getCause()).isInstanceOf(ResetCacheException.class);
            }
            Assertions.assertThat(parent.getResetCount()).as(label).isEqualTo((AGenericContinuousRecursiveHistoricalCacheQuery.MAX_TRIES + 1) * 2);
            Assertions.assertThat(parent.getSleepCount()).as(label).isEqualTo(AGenericContinuousRecursiveHistoricalCacheQuery.MAX_TRIES);
        }
    }

    @Test
    public void continuousScratchCacheUsesUnsynchronizedDelegate() {
        final RecursiveProbeParent parent = new RecursiveProbeParent(3, 2, true);
        final AGenericContinuousRecursiveHistoricalCacheQuery<RecValue> direct = (AGenericContinuousRecursiveHistoricalCacheQuery<RecValue>) parent.recursiveQuery();
        final Object scratchCache = Reflections.getFieldValue(direct, "cachedRecursionResults");
        final Object delegate = Reflections.getFieldValue(scratchCache, "delegate");
        Assertions.assertThat(delegate).isInstanceOf(EvictionMapLoadingCache.class);
        Assertions.assertThat(delegate instanceof SynchronizedEvictionMapLoadingCache).isFalse();
    }

    @Test
    public void continuousResetForRetryAcquiresParentMonitor() throws Exception {
        final MonitorCache parent = new MonitorCache();
        final MonitorContinuousQuery query = new MonitorContinuousQuery(parent);
        final CountDownLatch entered = query.getEntered();
        final CountDownLatch done = new CountDownLatch(1);
        final Thread worker = new Thread(() -> {
            query.invokeReset();
            done.countDown();
        }, "continuous-reset-for-retry");
        synchronized (parent) {
            worker.start();
            Assertions.assertThat(entered.await(10L, TimeUnit.SECONDS)).isTrue();
            Assertions.assertThat(done.await(100L, TimeUnit.MILLISECONDS))
                    .as("resetForRetry must block while the parent monitor is held")
                    .isFalse();
        }
        Assertions.assertThat(done.await(10L, TimeUnit.SECONDS)).isTrue();
        worker.join();
    }

    private static double sumPrices(final int fromDay, final int toDay) {
        double sum = 0D;
        for (int day = fromDay; day <= toDay; day++) {
            sum += price(day);
        }
        return sum;
    }

    private static double price(final int day) {
        return 100D + day;
    }

    private static FDate day(final int day) {
        return new FDate(BASE_MILLIS + day * DAY_MILLIS, 0);
    }

    private static int dayIndex(final FDate key) {
        return (int) ((key.millisValue() - BASE_MILLIS) / DAY_MILLIS);
    }

    private static RecursiveProbeParent newModeParent(final int mode) {
        switch (mode) {
        case 0:
            return new RecursiveProbeParent(3, 2, false);
        case 1:
            return new RecursiveProbeParent(3, 2, true);
        case 2:
            return new RecursiveProbeParent(3, true, null);
        case 3:
            return new RecursiveProbeParent(3, true, 2);
        default:
            throw new IllegalArgumentException("mode=" + mode);
        }
    }

    private static String modeLabel(final int mode) {
        switch (mode) {
        case 0:
            return "direct-unstable";
        case 1:
            return "direct-continuous";
        case 2:
            return "wrapper-continuous";
        case 3:
            return "wrapper-unstable";
        default:
            throw new IllegalArgumentException("mode=" + mode);
        }
    }

    private static final class MonitorCache extends AGenericHistoricalCache<FDate> {

        @Override
        protected IEvaluateGenericFDate<FDate> newLoadValue() {
            return pKey -> pKey.asFDate();
        }

        @Override
        protected FDate innerExtractKey(final FDate value) {
            return value;
        }
    }

    private static final class MonitorContinuousQuery extends AGenericContinuousRecursiveHistoricalCacheQuery<FDate> {
        private final CountDownLatch entered = new CountDownLatch(1);

        MonitorContinuousQuery(final MonitorCache parent) {
            super(parent, 3);
        }

        @Override
        protected FDate getInitialValue(final FDate previousKey) {
            return previousKey;
        }

        @Override
        protected void resetForRetry() {
            entered.countDown();
            super.resetForRetry();
        }

        CountDownLatch getEntered() {
            return entered;
        }

        void invokeReset() {
            resetForRetry();
        }
    }

    private static final class RecValue {
        private final FDate key;
        private final double value;

        RecValue(final FDate key, final double value) {
            this.key = key;
            this.value = value;
        }
    }

    private static final class RecursiveProbeParent extends AGenericHistoricalCache<RecValue> {

        private IGenericRecursiveHistoricalCacheQuery<RecValue> recursiveQuery;
        private final boolean continuous;
        private final boolean wrapper;
        private int resetCount;
        private int loadCount;
        private int recoveryClearCount;
        private int armedRuntimeResetDay = -1;
        private int runtimeResetsRemaining = 0;
        private boolean runtimeResetPersistent;
        private int armedInitialResetRemaining = 0;
        private boolean initialResetPersistent;
        private int sleepCount;
        private boolean manualClear;
        private boolean failUnrelatedRecoveryOnce;
        private int armedFaultDay = -1;
        private boolean manualClearObserved;
        private boolean nullRecursiveResult;
        private boolean flatLoadValue;
        private boolean useInitialValueInsteadOfFullRecursion;
        private int initialValueCallCount;

        RecursiveProbeParent(final int recursionCount, final int unstableRecursionCount) {
            this(recursionCount, unstableRecursionCount, false);
        }

        RecursiveProbeParent(final int recursionCount, final int unstableRecursionCount, final boolean continuous) {
            this.continuous = continuous;
            this.wrapper = false;
            this.recursiveQuery = newRecursiveQuery(recursionCount, unstableRecursionCount, continuous);
        }

        RecursiveProbeParent(final int recursionCount, final boolean wrapper, final Integer unstableRecursionCount) {
            this.continuous = unstableRecursionCount == null;
            this.wrapper = wrapper;
            this.recursiveQuery = newWrapperRecursiveQuery(recursionCount, unstableRecursionCount);
        }

        private IGenericRecursiveHistoricalCacheQuery<RecValue> newWrapperRecursiveQuery(final int recursionCount,
                final Integer unstableRecursionCount) {
            return new AGenericRecursiveHistoricalCacheQuery<RecValue>(this, recursionCount, unstableRecursionCount) {
                @Override
                protected RecValue getInitialValue(final FDate previousKey) {
                    return RecursiveProbeParent.this.initialRecValue(previousKey);
                }

                @Override
                protected boolean shouldUseInitialValueInsteadOfFullRecursion() {
                    return RecursiveProbeParent.this.useInitialValueInsteadOfFullRecursion;
                }
            };
        }

        private IGenericRecursiveHistoricalCacheQuery<RecValue> newRecursiveQuery(final int recursionCount,
                final int unstableRecursionCount, final boolean continuous) {
            if (continuous) {
                return new AGenericContinuousRecursiveHistoricalCacheQuery<RecValue>(this, recursionCount) {
                    @Override
                    protected RecValue getInitialValue(final FDate previousKey) {
                        return RecursiveProbeParent.this.initialRecValue(previousKey);
                    }

                    @Override
                    protected boolean shouldUseInitialValueInsteadOfFullRecursion() {
                        return RecursiveProbeParent.this.useInitialValueInsteadOfFullRecursion;
                    }

                    @Override
                    protected void resetForRetry() {
                        RecursiveProbeParent.this.recordReset();
                        super.resetForRetry();
                    }

                    @Override
                    protected void sleepForRetry(final int newTries) {
                        RecursiveProbeParent.this.onSleepRetry(newTries);
                    }
                };
            }
            return new AGenericUnstableRecursiveHistoricalCacheQuery<RecValue>(this, recursionCount,
                    unstableRecursionCount) {
                @Override
                protected RecValue getInitialValue(final FDate previousKey) {
                    return RecursiveProbeParent.this.initialRecValue(previousKey);
                }

                @Override
                protected boolean shouldUseInitialValueInsteadOfFullRecursion() {
                    return RecursiveProbeParent.this.useInitialValueInsteadOfFullRecursion;
                }

                @Override
                protected void resetForRetry() {
                    RecursiveProbeParent.this.recordReset();
                    super.resetForRetry();
                }

                @Override
                protected void sleepForRetry(final int newTries) {
                    RecursiveProbeParent.this.onSleepRetry(newTries);
                }
            };
        }

        private RecValue initialRecValue(final FDate previousKey) {
            initialValueCallCount++;
            if (initialResetPersistent) {
                throw new ResetCacheRuntimeException("injected persistent initial reset");
            }
            if (armedInitialResetRemaining > 0) {
                armedInitialResetRemaining--;
                throw new ResetCacheRuntimeException("injected initial reset");
            }
            if (failUnrelatedRecoveryOnce && getResetCount() >= 1) {
                failUnrelatedRecoveryOnce = false;
                throw new IllegalStateException("injected unrelated recovery failure");
            }
            if (nullRecursiveResult) {
                return null;
            }
            return new RecValue(previousKey, INITIAL_VALUE);
        }

        private void onSleepRetry(final int newTries) {
            sleepCount++;
        }

        private void recordReset() {
            if (!manualClear) {
                resetCount++;
            }
        }

        void prefillTimeline(final int maxDay) {
            if (continuous && !wrapper) {
                return;
            }
            final List<IGenericHistoricalEntry<RecValue>> entries = new ArrayList<>(maxDay + 1);
            for (int day = 0; day <= maxDay; day++) {
                final FDate key = day(day);
                entries.add(ImmutableGenericHistoricalEntry.of(key, new RecValue(key, 0D)));
            }
            for (final IGenericHistoricalEntry<RecValue> entry : entries) {
                getValuesMap().put(entry.getKey(), entry);
            }
        }

        void armScratchLoss(final int day) {
            this.armedFaultDay = day;
        }

        void armUnrelatedRecoveryFailure() {
            this.failUnrelatedRecoveryOnce = true;
        }

        void armRuntimeResetAtDay(final int day) {
            this.armedRuntimeResetDay = day;
            this.runtimeResetsRemaining = 1;
            this.runtimeResetPersistent = false;
        }

        void armRuntimeResetsAtDay(final int day, final int count) {
            this.armedRuntimeResetDay = day;
            this.runtimeResetsRemaining = count;
            this.runtimeResetPersistent = false;
        }

        void armPersistentRuntimeResetAtDay(final int day) {
            this.armedRuntimeResetDay = day;
            this.runtimeResetPersistent = true;
        }

        void armInitialResetOnce() {
            this.armedInitialResetRemaining = 1;
            this.initialResetPersistent = false;
        }

        void armInitialResets(final int count) {
            this.armedInitialResetRemaining = count;
            this.initialResetPersistent = false;
        }

        void armPersistentInitialReset() {
            this.initialResetPersistent = true;
        }

        void setNullRecursiveResult(final boolean nullRecursiveResult) {
            this.nullRecursiveResult = nullRecursiveResult;
        }

        void setFlatLoadValue(final boolean flatLoadValue) {
            this.flatLoadValue = flatLoadValue;
        }

        void setUseInitialValueInsteadOfFullRecursion(final boolean useInitialValueInsteadOfFullRecursion) {
            this.useInitialValueInsteadOfFullRecursion = useInitialValueInsteadOfFullRecursion;
        }

        void putLazyNullEntry(final int dayValue) {
            final FDate key = day(dayValue);
            getValuesMap().putDirectly(key, new IndexedGenericHistoricalEntry<RecValue>(internalMethods, key));
        }

        void putValueEntry(final int dayValue) {
            final FDate key = day(dayValue);
            getValuesMap().put(key, ImmutableGenericHistoricalEntry.of(key, new RecValue(key, price(dayValue))));
        }

        boolean isContinuous() {
            return continuous;
        }

        int getSleepCount() {
            return sleepCount;
        }

        int getLoadCount() {
            return loadCount;
        }

        int getInitialValueCallCount() {
            return initialValueCallCount;
        }

        int getRecoveryClearCount() {
            return recoveryClearCount;
        }

        RecValue computeAt(final FDate key) {
            return newLoadValue().evaluateGeneric(key);
        }

        IGenericRecursiveHistoricalCacheQuery<RecValue> recursiveQuery() {
            return recursiveQuery;
        }

        int getResetCount() {
            if (wrapper) {
                final Object delegate = Reflections.getFieldValue(recursiveQuery, "delegate");
                return ((Integer) Reflections.getFieldValue(delegate, "countResets")).intValue();
            }
            return resetCount;
        }

        boolean isManualClearObserved() {
            return manualClearObserved;
        }

        @Override
        public void clear() {
            // Keep the preloaded timeline values for the retry proof, and record that recovery cleared the parent.
            recoveryClearCount++;
        }

        @Override
        protected IEvaluateGenericFDate<RecValue> newLoadValue() {
            return this::loadValue;
        }

        private RecValue loadValue(final IFDateProvider keyProvider) {
            final FDate key = keyProvider.asFDate();
            final int day = dayIndex(key);
            if (day < 0) {
                return new RecValue(key, INITIAL_VALUE);
            } else if (day == 0) {
                return nullRecursiveResult ? null : new RecValue(key, price(day));
            }
            loadCount++;
            if (armedRuntimeResetDay == day) {
                if (runtimeResetPersistent) {
                    throw new ResetCacheRuntimeException("injected persistent runtime reset");
                }
                if (runtimeResetsRemaining > 0) {
                    runtimeResetsRemaining--;
                    if (runtimeResetsRemaining == 0) {
                        armedRuntimeResetDay = -1;
                    }
                    throw new ResetCacheRuntimeException("injected runtime reset");
                }
            }
            if (day == armedFaultDay) {
                armedFaultDay = -1;
                manualClear = true;
                manualClearObserved = true;
                try {
                    recursiveQuery.clear();
                    if (continuous) {
                        throw new ResetCacheRuntimeException("injected continuous scratch loss");
                    }
                } finally {
                    manualClear = false;
                }
            }
            if (flatLoadValue) {
                return nullRecursiveResult ? null : new RecValue(key, price(day));
            }
            final RecValue previous = recursiveQuery.getPreviousValue(key, day(day - 1));
            if (nullRecursiveResult) {
                return previous;
            }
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
    }
}
