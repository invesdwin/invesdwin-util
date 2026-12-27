package de.invesdwin.util.collections.loadingcache.historical.query.recursive.internal;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.loadingcache.historical.AHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.interceptor.IHistoricalCachePreviousKeysQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.query.IHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.query.recursive.IRecursiveHistoricalCacheQuery;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDateBuilder;

//CHECKSTYLE:OFF
@NotThreadSafe
public class FullRecursionKeysRevisitTest {
    //CHECKSTYLE:ON

    private static final long DAY_MILLIS = 24L * 60L * 60L * 1000L;
    private static final long BASE_MILLIS = FDateBuilder.newDate(2000, 1, 1).millisValue();

    @Test
    public void revisitCachedPredecessorKeepsOriginalWindowWithoutParentQuery() {
        final KeysParentFixture parent = new KeysParentFixture();
        final FullRecursionKeysResult predecessor = new FullRecursionKeysResult(parent, day(10), day(9),
                new StubRecursiveQuery(), 5, parent.query().setFutureNullEnabled());
        final List<FDate> originalWindow = keysOf(predecessor);
        Assertions.assertThat(originalWindow).isEqualTo(days(6, 10));
        Assertions.assertThat(parent.getPreviousKeysCalls()).isEqualTo(1);

        final FullRecursionKeysResult successor = predecessor.pushToNext(day(11), day(10));
        Assertions.assertThat(keysOf(successor)).isEqualTo(days(7, 11));
        Assertions.assertThat(keysOf(predecessor)).isEqualTo(days(6, 10));
        Assertions.assertThat(parent.getPreviousKeysCalls()).isEqualTo(1);

        final FullRecursionKeysResult secondSuccessor = successor.pushToNext(day(12), day(11));
        Assertions.assertThat(keysOf(secondSuccessor)).isEqualTo(days(8, 12));
        Assertions.assertThat(keysOf(successor)).isEqualTo(days(7, 11));
        Assertions.assertThat(keysOf(predecessor)).isEqualTo(days(6, 10));
        Assertions.assertThat(parent.getPreviousKeysCalls()).isEqualTo(1);
        Assertions.assertThat(keysOf(predecessor)).isEqualTo(originalWindow);
    }

    private static List<FDate> keysOf(final FullRecursionKeysResult result) {
        final List<FDate> keys = new ArrayList<>();
        try (ICloseableIterator<FDate> iterator = result.getFullRecursionKeys()) {
            while (iterator.hasNext()) {
                keys.add(iterator.next());
            }
        }
        return keys;
    }

    private static List<FDate> days(final int fromInclusive, final int toInclusive) {
        final List<FDate> result = new ArrayList<>(toInclusive - fromInclusive + 1);
        for (int day = fromInclusive; day <= toInclusive; day++) {
            result.add(day(day));
        }
        return result;
    }

    private static FDate day(final int day) {
        return new FDate(BASE_MILLIS + day * DAY_MILLIS, 0);
    }

    private static final class StubRecursiveQuery implements IRecursiveHistoricalCacheQuery<FullRecursionKeysResult> {
        @Override
        public void clear() {
        }

        @Override
        public int getRecursionCount() {
            return 5;
        }

        @Override
        public Integer getUnstableRecursionCount() {
            return null;
        }

        @Override
        public FullRecursionKeysResult getPreviousValue(final FDate key, final FDate previousKey) {
            return null;
        }

        @Override
        public FullRecursionKeysResult getPreviousValueIfPresent(final FDate key, final FDate previousKey) {
            return null;
        }

        @Override
        public FDate getKey(final FDate key) {
            return key;
        }

        @Override
        public FDate getOuterFirstRecursionKey() {
            return null;
        }
    }

    private static class KeysParentFixture extends AHistoricalCache<FDate> {
        private final AtomicInteger previousKeysCalls = new AtomicInteger();
        private final IHistoricalCachePreviousKeysQueryInterceptor countingPreviousKeys = new IHistoricalCachePreviousKeysQueryInterceptor() {
            @Override
            public Optional<FDate> getPreviousKey(final FDate key, final int shiftBackUnits) {
                return null;
            }

            @Override
            public ICloseableIterable<FDate> getPreviousKeys(final FDate key, final int shiftBackUnits) {
                previousKeysCalls.incrementAndGet();
                return null;
            }
        };

        KeysParentFixture() {
        }

        int getPreviousKeysCalls() {
            return previousKeysCalls.intValue();
        }

        @Override
        protected IHistoricalCachePreviousKeysQueryInterceptor newPreviousKeysQueryInterceptor() {
            return countingPreviousKeys;
        }

        @Override
        protected IEvaluateGenericFDate<FDate> newLoadValue() {
            return pKey -> pKey.asFDate();
        }

        @Override
        protected Integer getInitialMaximumSize() {
            return 1000;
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
