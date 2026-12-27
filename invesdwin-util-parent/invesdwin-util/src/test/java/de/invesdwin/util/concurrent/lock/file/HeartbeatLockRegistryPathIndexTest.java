package de.invesdwin.util.concurrent.lock.file;

import java.io.File;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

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
