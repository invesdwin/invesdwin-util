package de.invesdwin.util.collections.attributes;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.lang.reflection.Reflections;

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
    public void constructorSelectsDelegateByThreadSafetyAndHighConcurrency() {
        final String concurrent = "de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2ObjectMap";
        final String unsynchronized = "it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap";
        final String synchronizedMap = "de.invesdwin.util.collections.factory.primitive.SynchronizedTypedMaps$SynchronizedObject2ObjectMap";
        Assertions.assertThat(delegateClassName(new AttributesMap())).isEqualTo(concurrent);
        Assertions.assertThat(delegateClassName(new AttributesMap(false, true))).isEqualTo(unsynchronized);
        Assertions.assertThat(delegateClassName(new AttributesMap(true, false))).isEqualTo(synchronizedMap);
        Assertions.assertThat(delegateClassName(new AttributesMap(true, true))).isEqualTo(concurrent);
        Assertions.assertThat(delegateClassName(new AttributesMap(ILockCollectionFactory.getInstance(false))))
                .isEqualTo(unsynchronized);
        Assertions.assertThat(delegateClassName(new AttributesMap(ILockCollectionFactory.getInstance(true, false))))
                .isEqualTo(synchronizedMap);
        Assertions.assertThat(delegateClassName(new AttributesMap(ILockCollectionFactory.getInstance(true, true))))
                .isEqualTo(concurrent);
    }

    @Test
    public void concurrentGetOrCreatePublishesOneAtomicWinnerForAllCallers() throws Exception {
        assertAtomicWinnerWhenSuppliersOverlap(new AttributesMap());
        assertAtomicWinnerWhenSuppliersOverlap(new AttributesMap(true, false));
        assertAtomicWinnerWhenSuppliersOverlap(new WeakAttributesMap());
        assertAtomicWinnerWhenSuppliersOverlap(new SoftAttributesMap());
    }

    @Test
    public void recursiveGetOrCreateSupportsSameKeyNestedSupplier() {
        assertSameKeyRecursiveGetOrCreate(new AttributesMap());
        assertSameKeyRecursiveGetOrCreate(new WeakAttributesMap());
        assertSameKeyRecursiveGetOrCreate(new SoftAttributesMap());
    }

    @Test
    public void recursiveComputeIfAbsentSupportsSameKeyNestedMapping() {
        assertSameKeyRecursiveComputeIfAbsent(new AttributesMap());
        assertSameKeyRecursiveComputeIfAbsent(new WeakAttributesMap());
        assertSameKeyRecursiveComputeIfAbsent(new SoftAttributesMap());
    }

    private static String delegateClassName(final AttributesMap map) {
        final Object delegate = Reflections.getFieldValue(map, "delegate");
        return delegate.getClass().getName();
    }

    private static void assertRecursiveGetOrCreate(final IAttributesMapContract map) {
        final Object outer = map.getOrCreate("outer", () -> map.getOrCreate("inner", () -> Integer.valueOf(1)));
        Assertions.assertThat(outer).isEqualTo(1);
        Assertions.assertThat(map.get("outer")).isEqualTo(1);
        Assertions.assertThat(map.get("inner")).isEqualTo(1);
    }

    private static void assertSameKeyRecursiveGetOrCreate(final IAttributesMapContract map) {
        final Object recursive = map.getOrCreate("recursive",
                () -> map.getOrCreate("recursive", () -> Integer.valueOf(7)));
        Assertions.assertThat(recursive).isEqualTo(7);
        Assertions.assertThat(map.get("recursive")).isEqualTo(7);
    }

    private static void assertRecursiveComputeIfAbsent(final Map<String, Object> map) {
        final Object outer = map.computeIfAbsent("outer", key -> map.computeIfAbsent("inner",
                innerKey -> Integer.valueOf(2)));
        Assertions.assertThat(outer).isEqualTo(2);
        Assertions.assertThat(map.get("outer")).isEqualTo(2);
        Assertions.assertThat(map.get("inner")).isEqualTo(2);
    }

    private static void assertSameKeyRecursiveComputeIfAbsent(final Map<String, Object> map) {
        final Object recursive = map.computeIfAbsent("recursive",
                key -> map.computeIfAbsent("recursive", innerKey -> Integer.valueOf(8)));
        Assertions.assertThat(recursive).isEqualTo(8);
        Assertions.assertThat(map.get("recursive")).isEqualTo(8);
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
