package de.invesdwin.util.collections.loadingcache.historical;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import javax.annotation.concurrent.ThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDateBuilder;

/**
 * A cache that relies on gap-window and latest-value state must not serve rows from before its backing store is reset
 * and rewritten at the same keys. The reset counter is the signal the store provides for that rewrite.
 */
@ThreadSafe
public class GapHistoricalCacheSourceResetTest {

    @Test
    public void testResetIndexInvalidatesGapWindowAndLatestValueCache() {
        final ResettableCache cache = new ResettableCache();
        final List<LabeledValue> oldSource = new ArrayList<>();
        oldSource.add(new LabeledValue(FDateBuilder.newDate(2000, 1, 1), "old-1"));
        oldSource.add(new LabeledValue(FDateBuilder.newDate(2000, 1, 2), "old-2"));
        oldSource.add(new LabeledValue(FDateBuilder.newDate(2000, 1, 3), "old-3"));
        cache.setSource(oldSource);

        final FDate second = FDateBuilder.newDate(2000, 1, 2);
        final FDate fourth = FDateBuilder.newDate(2000, 1, 4);
        Assertions.checkEquals("old-2", cache.query().getValue(second).label);
        Assertions.checkEquals("old-3", cache.query().getValue(fourth).label);

        //same-key rewrite to later dates: both the buffered gap window and the latest-value cache hold pre-reset rows
        final List<LabeledValue> newSource = new ArrayList<>();
        newSource.add(new LabeledValue(FDateBuilder.newDate(2000, 1, 10), "new-10"));
        newSource.add(new LabeledValue(FDateBuilder.newDate(2000, 1, 11), "new-11"));
        cache.replaceSourceAndIncrementResetIndex(newSource);

        final FDate twelfth = FDateBuilder.newDate(2000, 1, 12);
        final FDate tenth = FDateBuilder.newDate(2000, 1, 10);
        Assertions.checkEquals("new-11", cache.query().getValue(twelfth).label);
        Assertions.checkEquals("new-10", cache.query().getValue(tenth).label);
    }

    @ThreadSafe
    private static final class ResettableCache extends AGapHistoricalCache<LabeledValue> {

        private final AtomicInteger resetIndex = new AtomicInteger();
        private List<LabeledValue> source = new ArrayList<>();

        public void setSource(final List<LabeledValue> source) {
            this.source = source;
        }

        public void replaceSourceAndIncrementResetIndex(final List<LabeledValue> source) {
            this.source = source;
            resetIndex.incrementAndGet();
        }

        @Override
        protected Integer getInitialMaximumSize() {
            return 0;
        }

        @Override
        protected int getDataSourceResetIndex() {
            return resetIndex.get();
        }

        @Override
        protected Iterable<LabeledValue> readAllValuesAscendingFrom(final FDate key) {
            final List<LabeledValue> result = new ArrayList<>();
            for (final LabeledValue value : source) {
                if (!value.key.isBeforeNotNullSafe(key)) {
                    result.add(value);
                }
            }
            return result;
        }

        @Override
        protected LabeledValue readLatestValueFor(final FDate key) {
            LabeledValue latest = null;
            for (final LabeledValue value : source) {
                if (value.key.isBeforeOrEqualToNotNullSafe(key)) {
                    latest = value;
                } else {
                    break;
                }
            }
            return latest;
        }

        @Override
        protected FDate innerExtractKey(final LabeledValue value) {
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

    private static final class LabeledValue {

        private final FDate key;
        private final String label;

        private LabeledValue(final FDate key, final String label) {
            this.key = key;
            this.label = label;
        }
    }
}
