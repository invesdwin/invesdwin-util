package de.invesdwin.util.collections.fast.concurrent;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.factory.ILockCollectionFactory;

@NotThreadSafe
public class FastIterableDelegateMapSnapshotRaceTest {

    @Test
    public void lockFreeIsEmptyDoesNotNpeWhileSnapshotArraysResetConcurrently() throws Exception {
        final TogglingSnapshotMap map = new TogglingSnapshotMap();
        Assertions.assertThat(map.isEmpty()).isTrue();
        final AtomicBoolean running = new AtomicBoolean(true);
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final CountDownLatch start = new CountDownLatch(1);
        final Thread resetter = new Thread(() -> {
            try {
                start.await();
                long iterations = 0;
                while (running.get() && iterations < 500_000L) {
                    map.installSnapshots();
                    map.clearSnapshots();
                    iterations++;
                }
            } catch (final Throwable t) {
                failure.compareAndSet(null, t);
            }
        }, "fast-map-snapshot-resetter");
        final Thread reader = new Thread(() -> {
            try {
                start.await();
                long iterations = 0;
                while (running.get()) {
                    map.isEmpty();
                    iterations++;
                }
            } catch (final Throwable t) {
                failure.compareAndSet(null, t);
            }
        }, "fast-map-snapshot-reader");
        resetter.start();
        reader.start();
        start.countDown();
        resetter.join(10_000);
        running.set(false);
        reader.join(10_000);
        Assertions.assertThat(resetter.isAlive()).isFalse();
        Assertions.assertThat(reader.isAlive()).isFalse();
        Assertions.assertThat(failure.get()).isNull();
        Assertions.assertThat(map.publishedSnapshotReads()).isGreaterThan(0L);
    }

    private static final class TogglingSnapshotMap extends ASynchronizedFastIterableDelegateMap<String, String> {

        private static final String[] KEYS = { "probe" };
        private static final String[] VALUES = { "value" };
        private volatile long publishedSnapshotReads;

        TogglingSnapshotMap() {
            super(ILockCollectionFactory.getInstance(false).newConcurrentMap());
        }

        @Override
        protected Map<String, String> newDelegate() {
            throw new UnsupportedOperationException();
        }

        synchronized void installSnapshots() {
            keyArray = KEYS;
            valueArray = VALUES;
        }

        synchronized void clearSnapshots() {
            refreshFastIterable();
        }

        @Override
        public boolean isEmpty() {
            final boolean result = super.isEmpty();
            publishedSnapshotReads++;
            return result;
        }

        long publishedSnapshotReads() {
            return publishedSnapshotReads;
        }
    }

}
