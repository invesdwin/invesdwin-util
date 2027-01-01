package de.invesdwin.util.collections.loadingcache.historical.generic.query.recursive.internal;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.iterable.buffer.BufferingIterator;
import de.invesdwin.util.collections.loadingcache.historical.generic.AGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.interceptor.IGenericHistoricalCachePreviousKeysQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.recursive.IGenericRecursiveHistoricalCacheQuery;
import de.invesdwin.util.concurrent.reference.IMutableReference;
import de.invesdwin.util.lang.reflection.Reflections;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDateBuilder;
import de.invesdwin.util.time.date.millis.FDateNanos;

//CHECKSTYLE:OFF
@NotThreadSafe
public class FullRecursionKeysCopyCostTest {
    //CHECKSTYLE:ON

    private static final long DAY_MILLIS = 24L * 60L * 60L * 1000L;
    private static final long BASE_MILLIS = FDateBuilder.newDate(2000, 1, 1).millisValue();
    private static final int[] WINDOWS = new int[] { 32, 128, 512 };
    private static volatile long blackhole;

    @Test
    public void pushCopiesWindowNodesWithoutSharingPredecessor() {
        for (final int windowSize : WINDOWS) {
            final Measured measured = measureWindow(windowSize, false);
            Assertions.assertThat(measured.predecessorNodes).hasSize(windowSize);
            Assertions.assertThat(measured.successorNodes).hasSize(windowSize);
            Assertions.assertThat(measured.sharedNodes)
                    .as("window=" + windowSize + " successor must share no predecessor nodes")
                    .isZero();
            Assertions.assertThat(measured.predecessorKeys).hasSize(windowSize);
            Assertions.assertThat(measured.successorKeys).hasSize(windowSize);
            Assertions.assertThat(measured.predecessorKeys).isEqualTo(measured.predecessorKeysSnapshot);
        }
    }

    @Test
    public void copyVsConsumedPredecessorTimingIsRecorded() {
        for (final int windowSize : WINDOWS) {
            final Measured measured = measureWindow(windowSize, true);
            Assertions.assertThat(measured.copyMedianNanos).isGreaterThan(0L);
            Assertions.assertThat(measured.inlineMedianNanos).isGreaterThan(0L);
        }
    }

    private static Measured measureWindow(final int windowSize, final boolean captureTiming) {
        final KeysParentFixture parent = new KeysParentFixture();
        final int keyDay = windowSize + 10;
        final FullRecursionKeysResult predecessor = new FullRecursionKeysResult(parent, day(keyDay), day(keyDay - 1),
                new StubRecursiveQuery(), windowSize, parent.query().setFutureNullEnabled());
        final List<FDate> predecessorKeysBefore = keysOf(predecessor);
        final List<Object> predecessorNodes = nodeChain(dataOf(predecessor));
        final List<FDate> predecessorKeysSnapshot = new ArrayList<>(predecessorKeysBefore);

        final FullRecursionKeysResult successor = predecessor.pushToNext(day(keyDay + 1), day(keyDay));
        final List<FDate> successorKeys = keysOf(successor);
        final List<FDate> predecessorKeys = keysOf(predecessor);
        final List<Object> successorNodes = nodeChain(dataOf(successor));
        int shared = 0;
        for (final Object node : successorNodes) {
            if (predecessorNodes.contains(node)) {
                shared++;
            }
        }

        final int warmup = 200;
        final int reps = 200;
        final BufferingIterator<FDate> copiedInput = nodeWindow(predecessorNodes);
        final BufferingIterator<FDate> consumedInput = nodeWindow(predecessorNodes);
        long copyMedianNanos = 0L;
        long inlineMedianNanos = 0L;
        if (captureTiming) {
        for (int i = 0; i < 200; i++) {
            final BufferingIterator<FDate> copy = predecessor.copyData(copiedInput);
            predecessor.pushEntry(copy, day(keyDay + 2 + i));
            predecessor.pushEntry(consumedInput, day(keyDay + 2 + i));
            blackhole += copy.size() + consumedInput.size();
        }
        final long[] copyNanos = new long[reps];
        final long[] inlineNanos = new long[reps];
        for (int i = 0; i < reps; i++) {
            final FDate nextDay = day(keyDay + 2 + warmup + i);
            final long copyStart = FDateNanos.elapsedNanos();
            final BufferingIterator<FDate> copy = predecessor.copyData(copiedInput);
            predecessor.pushEntry(copy, nextDay);
            final long copyElapsed = FDateNanos.elapsedNanos() - copyStart;
            blackhole += copy.size();

            final long inlineStart = FDateNanos.elapsedNanos();
            predecessor.pushEntry(consumedInput, nextDay);
            final long inlineElapsed = FDateNanos.elapsedNanos() - inlineStart;
            blackhole += consumedInput.size();

            copyNanos[i] = copyElapsed;
            inlineNanos[i] = inlineElapsed;
        }
        sortLongs(copyNanos);
        sortLongs(inlineNanos);
        copyMedianNanos = copyNanos[reps / 2];
        inlineMedianNanos = inlineNanos[reps / 2];
        }
        return new Measured(predecessorKeys, predecessorKeysSnapshot, successorKeys, predecessorNodes, successorNodes,
                shared, copyMedianNanos, inlineMedianNanos);
    }

    private static BufferingIterator<FDate> nodeWindow(final List<Object> nodes) {
        final BufferingIterator<FDate> window = new BufferingIterator<>();
        for (final Object node : nodes) {
            final FDate value = (FDate) Reflections.getFieldValue(node, "value");
            window.add(value);
        }
        Assertions.assertThat(window.size()).isEqualTo(nodes.size());
        return window;
    }

    private static BufferingIterator<FDate> dataOf(final FullRecursionKeysResult result) {
        final IMutableReference<?> dataRef = (IMutableReference<?>) Reflections.getFieldValue(result, "dataRef");
        return (BufferingIterator<FDate>) dataRef.get();
    }

    private static void sortLongs(final long[] values) {
        for (int i = 1; i < values.length; i++) {
            final long value = values[i];
            int j = i - 1;
            while (j >= 0 && values[j] > value) {
                values[j + 1] = values[j];
                j--;
            }
            values[j + 1] = value;
        }
    }

    private static List<Object> nodeChain(final BufferingIterator<?> data) {
        final List<Object> nodes = new ArrayList<>();
        Object current = Reflections.getFieldValue(data, "head");
        while (current != null) {
            nodes.add(current);
            current = Reflections.getFieldValue(current, "next");
        }
        return nodes;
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

    private static FDate day(final int day) {
        return new FDate(BASE_MILLIS + day * DAY_MILLIS, 0);
    }

    private static final class Measured {
        private final List<FDate> predecessorKeys;
        private final List<FDate> predecessorKeysSnapshot;
        private final List<FDate> successorKeys;
        private final List<Object> predecessorNodes;
        private final List<Object> successorNodes;
        private final int sharedNodes;
        private final long copyMedianNanos;
        private final long inlineMedianNanos;

        Measured(final List<FDate> predecessorKeys, final List<FDate> predecessorKeysSnapshot,
                final List<FDate> successorKeys, final List<Object> predecessorNodes, final List<Object> successorNodes,
                final int sharedNodes, final long copyMedianNanos, final long inlineMedianNanos) {
            this.predecessorKeys = predecessorKeys;
            this.predecessorKeysSnapshot = predecessorKeysSnapshot;
            this.successorKeys = successorKeys;
            this.predecessorNodes = predecessorNodes;
            this.successorNodes = successorNodes;
            this.sharedNodes = sharedNodes;
            this.copyMedianNanos = copyMedianNanos;
            this.inlineMedianNanos = inlineMedianNanos;
        }
    }

    private static final class StubRecursiveQuery implements IGenericRecursiveHistoricalCacheQuery<FullRecursionKeysResult> {
        @Override
        public void clear() {
        }

        @Override
        public int getRecursionCount() {
            return 64;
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

    private static final class KeysParentFixture extends AGenericHistoricalCache<FDate> {
        private final AtomicInteger previousKeysCalls = new AtomicInteger();
        private final IGenericHistoricalCachePreviousKeysQueryInterceptor countingPreviousKeys = new IGenericHistoricalCachePreviousKeysQueryInterceptor() {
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

        @Override
        protected IGenericHistoricalCachePreviousKeysQueryInterceptor newPreviousKeysQueryInterceptor() {
            return countingPreviousKeys;
        }

        @Override
        protected IEvaluateGenericFDate<FDate> newLoadValue() {
            return pKey -> pKey.asFDate();
        }

        @Override
        protected Integer getInitialMaximumSize() {
            return 10000;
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
