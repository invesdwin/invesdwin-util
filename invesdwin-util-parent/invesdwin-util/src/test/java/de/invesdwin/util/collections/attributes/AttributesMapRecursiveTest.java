package de.invesdwin.util.collections.attributes;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;

@NotThreadSafe
public class AttributesMapRecursiveTest {

    @Test
    public void recursiveGetOrCreateSupportsNestedSupplierCallsWithMapDelegate() {
        assertRecursiveGetOrCreate(new AttributesMap());
        assertRecursiveGetOrCreate(new WeakAttributesMap());
        assertRecursiveGetOrCreate(new SoftAttributesMap());
    }

    @Test
    public void recursiveComputeIfAbsentSupportsNestedMappingCalls() {
        assertRecursiveComputeIfAbsent(new AttributesMap());
        assertRecursiveComputeIfAbsent(new WeakAttributesMap());
        assertRecursiveComputeIfAbsent(new SoftAttributesMap());
    }

    @Test
    public void concurrentGetOrCreatePublishesOneAtomicWinnerForAllCallers() throws Exception {
        assertAtomicWinnerWhenSuppliersOverlap(new AttributesMap());
        assertAtomicWinnerWhenSuppliersOverlap(new WeakAttributesMap());
        assertAtomicWinnerWhenSuppliersOverlap(new SoftAttributesMap());
    }

    private static void assertRecursiveGetOrCreate(final IAttributesMapContract map) {
        final Object outer = map.getOrCreate("outer", () -> map.getOrCreate("inner", () -> Integer.valueOf(1)));
        Assertions.assertThat(outer).isEqualTo(1);
        Assertions.assertThat(map.get("outer")).isEqualTo(1);
        Assertions.assertThat(map.get("inner")).isEqualTo(1);
    }

    private static void assertRecursiveComputeIfAbsent(final Map<String, Object> map) {
        final Object outer = map.computeIfAbsent("outer", key -> map.computeIfAbsent("inner",
                innerKey -> Integer.valueOf(2)));
        Assertions.assertThat(outer).isEqualTo(2);
        Assertions.assertThat(map.get("outer")).isEqualTo(2);
        Assertions.assertThat(map.get("inner")).isEqualTo(2);
    }

    private static void assertAtomicWinnerWhenSuppliersOverlap(final IAttributesMapContract map) throws Exception {
        final CountDownLatch suppliersEntered = new CountDownLatch(2);
        final Object valueA = new Object();
        final Object valueB = new Object();
        final Object[] results = new Object[2];
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final Thread threadA = new Thread(() -> {
            try {
                results[0] = map.getOrCreate("probe", () -> awaitSupplierValue(suppliersEntered, valueA));
            } catch (final Throwable t) {
                failure.compareAndSet(null, t);
            }
        }, "attributes-supplier-a");
        final Thread threadB = new Thread(() -> {
            try {
                results[1] = map.getOrCreate("probe", () -> awaitSupplierValue(suppliersEntered, valueB));
            } catch (final Throwable t) {
                failure.compareAndSet(null, t);
            }
        }, "attributes-supplier-b");
        threadA.start();
        threadB.start();
        threadA.join(10_000);
        threadB.join(10_000);
        Assertions.assertThat(threadA.isAlive()).isFalse();
        Assertions.assertThat(threadB.isAlive()).isFalse();
        Assertions.assertThat(failure.get()).isNull();
        Assertions.assertThat(results[0] != null && results[1] != null).isTrue();
        Assertions.assertThat(results[0] == results[1]).as("putIfAbsent must return one atomic winner").isTrue();
        Assertions.assertThat(map.get("probe") == results[0]).isTrue();
    }

    private static Object awaitSupplierValue(final CountDownLatch suppliersEntered, final Object value) {
        suppliersEntered.countDown();
        try {
            Assertions.checkTrue(suppliersEntered.await(10L, TimeUnit.SECONDS),
                    "both supplier calls must overlap before either map insertion");
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return value;
    }

}
