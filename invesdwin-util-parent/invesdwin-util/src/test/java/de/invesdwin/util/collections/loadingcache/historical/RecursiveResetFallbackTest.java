package de.invesdwin.util.collections.loadingcache.historical;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.loadingcache.historical.query.recursive.IRecursiveHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.query.recursive.internal.AContinuousRecursiveHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.query.recursive.internal.AUnstableRecursiveHistoricalCacheQuery;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDateBuilder;
import de.invesdwin.util.time.date.IFDateProvider;

//CHECKSTYLE:OFF
@NotThreadSafe
public class RecursiveResetFallbackTest {
    //CHECKSTYLE:ON

    private static final long DAY_MILLIS = 24L * 60L * 60L * 1000L;
    private static final long BASE_MILLIS = FDateBuilder.newDate(2000, 1, 1).millisValue();
    private static final long INITIAL_VALUE = 12L;

    @Test
    public void scratchLossDuringRecursionRecoversByResetAndRetry() {
        final int recursionCount = 3;
        final int unstableRecursionCount = 2;
        final int faultDay = 98;
        final RecursiveProbeParent parent = new RecursiveProbeParent(recursionCount, unstableRecursionCount);
        parent.prefillTimeline(110);
        parent.armScratchLoss(faultDay);
        final RecValue result = parent.computeAt(day(100));
        Assertions.assertThat(result.value).isEqualTo(INITIAL_VALUE + sumPrices(95, 100));
        Assertions.assertThat(parent.getResetCount()).isEqualTo(1);
        Assertions.assertThat(parent.isManualClearObserved()).isTrue();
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
        final RecursiveProbeParent parent = new RecursiveProbeParent(3, 2);
        parent.prefillTimeline(110);
        parent.armScratchLoss(98);
        parent.armUnrelatedRecoveryFailure();
        try {
            parent.computeAt(day(100));
            Assertions.fail("unrelated recovery failure should propagate");
        } catch (final IllegalStateException e) {
            Assertions.assertThat(e.getMessage()).isEqualTo("injected unrelated recovery failure");
        }
        Assertions.assertThat(parent.getResetCount()).isEqualTo(1);
    }

    @Test
    public void continuousColdRecursionHandlesUnsetRecursionWindow() {
        final RecursiveProbeParent parent = new RecursiveProbeParent(3, 2, true);
        final RecValue result = parent.computeAt(day(4));
        Assertions.assertThat(result).isNotNull();
        Assertions.assertThat(parent.getResetCount()).isZero();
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

    private static final class RecValue {
        private final FDate key;
        private final double value;

        RecValue(final FDate key, final double value) {
            this.key = key;
            this.value = value;
        }
    }

    private static final class RecursiveProbeParent extends AHistoricalCache<RecValue> {

        private IRecursiveHistoricalCacheQuery<RecValue> recursiveQuery;
        private int resetCount;
        private boolean manualClear;
        private boolean failUnrelatedRecoveryOnce;
        private int armedFaultDay = -1;
        private boolean manualClearObserved;

        RecursiveProbeParent(final int recursionCount, final int unstableRecursionCount) {
            this(recursionCount, unstableRecursionCount, false);
        }

        RecursiveProbeParent(final int recursionCount, final int unstableRecursionCount, final boolean continuous) {
            this.recursiveQuery = newRecursiveQuery(recursionCount, unstableRecursionCount, continuous);
        }

        private IRecursiveHistoricalCacheQuery<RecValue> newRecursiveQuery(final int recursionCount,
                final int unstableRecursionCount, final boolean continuous) {
            if (continuous) {
                return new AContinuousRecursiveHistoricalCacheQuery<RecValue>(this, recursionCount) {
                    @Override
                    protected RecValue getInitialValue(final FDate previousKey) {
                        return RecursiveProbeParent.this.initialRecValue(previousKey);
                    }

                    @Override
                    protected void resetForRetry() {
                        RecursiveProbeParent.this.recordReset();
                        super.resetForRetry();
                    }
                };
            }
            return new AUnstableRecursiveHistoricalCacheQuery<RecValue>(this, recursionCount,
                    unstableRecursionCount) {
                @Override
                protected RecValue getInitialValue(final FDate previousKey) {
                    return RecursiveProbeParent.this.initialRecValue(previousKey);
                }

                @Override
                protected void resetForRetry() {
                    RecursiveProbeParent.this.recordReset();
                    super.resetForRetry();
                }
            };
        }

        private RecValue initialRecValue(final FDate previousKey) {
            if (failUnrelatedRecoveryOnce && resetCount >= 1) {
                failUnrelatedRecoveryOnce = false;
                throw new IllegalStateException("injected unrelated recovery failure");
            }
            return new RecValue(previousKey, INITIAL_VALUE);
        }

        private void recordReset() {
            if (!manualClear) {
                resetCount++;
            }
        }

        void prefillTimeline(final int maxDay) {
            final List<IHistoricalEntry<RecValue>> entries = new ArrayList<>(maxDay + 1);
            for (int day = 0; day <= maxDay; day++) {
                final FDate key = day(day);
                entries.add(ImmutableHistoricalEntry.of(key, new RecValue(key, 0D)));
            }
            for (final IHistoricalEntry<RecValue> entry : entries) {
                getValuesMap().put(entry.getKey(), entry);
            }
        }

        void armScratchLoss(final int day) {
            this.armedFaultDay = day;
        }

        void armUnrelatedRecoveryFailure() {
            this.failUnrelatedRecoveryOnce = true;
        }

        RecValue computeAt(final FDate key) {
            return newLoadValue().evaluateGeneric(key);
        }

        IRecursiveHistoricalCacheQuery<RecValue> recursiveQuery() {
            return recursiveQuery;
        }

        int getResetCount() {
            return resetCount;
        }

        boolean isManualClearObserved() {
            return manualClearObserved;
        }

        @Override
        public void clear() {
            // Keep the preloaded timeline values for the retry proof.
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
                return new RecValue(key, price(day));
            }
            if (day == armedFaultDay) {
                armedFaultDay = -1;
                manualClear = true;
                manualClearObserved = true;
                try {
                    recursiveQuery.clear();
                } finally {
                    manualClear = false;
                }
            }
            final RecValue previous = recursiveQuery.getPreviousValue(key, day(day - 1));
            return new RecValue(key, price(day) + previous.value);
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
