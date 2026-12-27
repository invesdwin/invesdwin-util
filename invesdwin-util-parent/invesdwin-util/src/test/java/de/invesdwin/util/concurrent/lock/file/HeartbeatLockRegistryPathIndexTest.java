package de.invesdwin.util.concurrent.lock.file;

import java.io.File;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import de.invesdwin.util.assertions.Assertions;

/**
 * Registry lookups are indexed by the absolute path string rather than scanned linearly over File keys, and a
 * collected holder is removed only conditionally so a concurrent re-registration of the same path is not evicted.
 */
@NotThreadSafe
public class HeartbeatLockRegistryPathIndexTest {

    private static final int PRUNE_HAS_LIVE = 1;
    private static final int PRUNE_DESCRIBE = 2;
    private static final int PRUNE_REMOVE = 3;

    @TempDir
    private File tempDir;

    @Test
    public void registryKeysAreAbsolutePathStringsAndCollectedHoldersArePruned() throws Exception {
        final File lockFile = new File(tempDir, "indexed.lock");
        final Holder holder = startHolder(new HeartbeatFileChannelLock(lockFile));
        try {
            Assertions.assertThat(holder.locked.get()).as("the holder must take the lock").isTrue();
            final Map<?, ?> registry = registry();
            for (final Object key : registry.keySet()) {
                Assertions.assertThat(key).isInstanceOf(String.class);
            }
            Assertions.assertThat(registry.containsKey(lockFile.getAbsolutePath()))
                    .as("the registration must be keyed by its absolute path string")
                    .isTrue();
            Assertions.assertThat(registry.containsKey(lockFile))
                    .as("no File spelling may remain as a key")
                    .isFalse();
            Assertions.assertThat(HeartbeatFileChannelLockRegistry.hasLiveLocalInstance(lockFile)).isTrue();
            Assertions.assertThat(HeartbeatFileChannelLockRegistry.describeLocalClaim(lockFile))
                    .contains("acquirer=[heartbeat-lock-holder");

            final File collectedFile = new File(tempDir, "collected.lock");
            final String collectedKey = collectedFile.getAbsolutePath();
            putRaw(registry, collectedKey, new WeakReference<>(null));
            Assertions.assertThat(registry.containsKey(collectedKey)).isTrue();
            Assertions.assertThat(HeartbeatFileChannelLockRegistry.hasLiveLocalInstance(collectedFile)).isFalse();
            Assertions.assertThat(registry.containsKey(collectedKey))
                    .as("a lookup must prune the collected holder entry")
                    .isFalse();

            putRaw(registry, collectedKey, new WeakReference<>(null));
            Assertions.assertThat(HeartbeatFileChannelLockRegistry.describeLocalClaim(collectedFile))
                    .isEqualTo("<no live registry entry>");
            Assertions.assertThat(registry.containsKey(collectedKey))
                    .as("a diagnostic lookup must prune the collected holder entry")
                    .isFalse();
        } finally {
            holder.release();
        }
        Assertions.assertThat(registry().containsKey(lockFile.getAbsolutePath()))
                .as("the holder unlock must leave no registration behind")
                .isFalse();
    }

    @Test
    public void conditionalPruneKeepsConcurrentLiveReregistrationForAllLookupPaths() throws Exception {
        assertConditionalPruneKeepsLiveReregistration(PRUNE_HAS_LIVE, "has-live.lock");
        assertConditionalPruneKeepsLiveReregistration(PRUNE_DESCRIBE, "describe-live.lock");
        assertConditionalPruneKeepsLiveReregistration(PRUNE_REMOVE, "remove-live.lock");
    }

    private void assertConditionalPruneKeepsLiveReregistration(final int mode, final String fileName)
            throws Exception {
        final File lockFile = new File(tempDir, fileName);
        final Map<?, ?> registry = registry();
        final String collectedKey = lockFile.getAbsolutePath();
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        putRaw(registry, collectedKey, new BlockingCollectedReference(entered, release));
        Assertions.assertThat(registry.containsKey(collectedKey)).isTrue();

        final CountDownLatch actionDone = new CountDownLatch(1);
        final AtomicReference<Object> actionResult = new AtomicReference<>();
        final HeartbeatFileChannelLock probeLock = mode == PRUNE_REMOVE
                ? new HeartbeatFileChannelLock(lockFile)
                : null;
        final Thread action = new Thread(() -> {
            if (mode == PRUNE_HAS_LIVE) {
                actionResult.set(HeartbeatFileChannelLockRegistry.hasLiveLocalInstance(lockFile));
            } else if (mode == PRUNE_DESCRIBE) {
                actionResult.set(HeartbeatFileChannelLockRegistry.describeLocalClaim(lockFile));
            } else {
                HeartbeatFileChannelLockRegistry.remove(probeLock);
            }
            actionDone.countDown();
        }, "stale-prune-lookup");
        action.start();
        Assertions.assertThat(entered.await(10L, TimeUnit.SECONDS))
                .as("the stale lookup must reach the collected reference")
                .isTrue();

        final Holder liveHolder = startHolder(new HeartbeatFileChannelLock(lockFile));
        try {
            Assertions.assertThat(liveHolder.locked.get()).as("the concurrent holder must take the lock").isTrue();
            Assertions.assertThat(registry.containsKey(collectedKey))
                    .as("the concurrent holder must be registered before the stale reference returns")
                    .isTrue();
            release.countDown();
            Assertions.assertThat(actionDone.await(10L, TimeUnit.SECONDS))
                    .as("the stale lookup must finish after the collection latch releases")
                    .isTrue();
            action.join();
            Assertions.assertThat(registry.containsKey(collectedKey))
                    .as("conditional remove must not evict the concurrently re-registered live holder")
                    .isTrue();
            Assertions.assertThat(HeartbeatFileChannelLockRegistry.hasLiveLocalInstance(lockFile))
                    .as("the re-registered live holder must survive the prune")
                    .isTrue();
            Assertions.assertThat(HeartbeatFileChannelLockRegistry.describeLocalClaim(lockFile))
                    .contains("acquirer=[heartbeat-lock-holder");
        } finally {
            liveHolder.release();
        }
        Assertions.assertThat(registry.containsKey(collectedKey))
                .as("the live holder unlock must leave no registration behind")
                .isFalse();
    }

    private static final class BlockingCollectedReference extends WeakReference<FileChannelLock> {
        private final CountDownLatch entered;
        private final CountDownLatch release;

        private BlockingCollectedReference(final CountDownLatch entered, final CountDownLatch release) {
            super(null);
            this.entered = entered;
            this.release = release;
        }

        @Override
        public FileChannelLock get() {
            entered.countDown();
            try {
                release.await();
            } catch (final InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return super.get();
        }
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private static void putRaw(final Map<?, ?> registry, final String key, final WeakReference<?> value) {
        ((Map) registry).put(key, value);
    }

    private static Map<?, ?> registry() throws Exception {
        final Field field = HeartbeatFileChannelLockRegistry.class.getDeclaredField("REGISTRY");
        field.setAccessible(true);
        return (Map<?, ?>) field.get(null);
    }

    private Holder startHolder(final HeartbeatFileChannelLock lock) {
        final Holder holder = new Holder(lock);
        holder.start();
        return holder;
    }

    @NotThreadSafe
    private static final class Holder {

        private final AtomicBoolean locked = new AtomicBoolean();
        private final CountDownLatch ready = new CountDownLatch(1);
        private final CountDownLatch release = new CountDownLatch(1);
        private final Thread thread;

        private Holder(final HeartbeatFileChannelLock lock) {
            this.thread = new Thread(() -> {
                locked.set(lock.tryLock());
                ready.countDown();
                try {
                    release.await();
                } catch (final InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                lock.unlock();
            }, "heartbeat-lock-holder");
        }

        private void start() {
            thread.start();
            try {
                ready.await();
            } catch (final InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        private void release() throws InterruptedException {
            release.countDown();
            thread.join(10000);
        }
    }
}
