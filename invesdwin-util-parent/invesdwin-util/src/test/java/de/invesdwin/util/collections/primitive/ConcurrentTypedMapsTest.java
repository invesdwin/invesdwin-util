package de.invesdwin.util.collections.primitive;

import java.util.AbstractMap;
import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.eviction.ConcurrentArrayLeastRecentlyAddedMap;
import de.invesdwin.util.collections.factory.primitive.IPrimitiveLockCollectionFactory;
import de.invesdwin.util.collections.primitive.intkey.ConcurrentInt2FloatMap;
import de.invesdwin.util.collections.primitive.intkey.ConcurrentInt2IntMap;
import de.invesdwin.util.collections.primitive.intkey.ConcurrentInt2LongMap;
import de.invesdwin.util.collections.primitive.intkey.ConcurrentInt2ObjectMap;
import de.invesdwin.util.collections.primitive.longkey.ConcurrentLong2FloatMap;
import de.invesdwin.util.collections.primitive.longkey.ConcurrentLong2IntMap;
import de.invesdwin.util.collections.primitive.longkey.ConcurrentLong2LongMap;
import de.invesdwin.util.collections.primitive.longkey.ConcurrentLong2ObjectMap;
import de.invesdwin.util.collections.primitive.longkey.striped.StripedNonBlockingHashMapLong;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2BooleanMap;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2DoubleMap;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2IntMap;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2LongMap;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2ObjectMap;
import de.invesdwin.util.collections.primitive.objkey.striped.StripedNonBlockingHashMap;
import de.invesdwin.util.collections.primitive.objkey.striped.StripedNonBlockingIdentityHashMap;
import de.invesdwin.util.collections.primitive.readwrite.ReadWriteLockedInt2IntMap;
import de.invesdwin.util.collections.primitive.readwrite.ReadWriteLockedInt2ObjectLinkedMap;
import de.invesdwin.util.collections.primitive.readwrite.ReadWriteLockedInt2ObjectMap;
import de.invesdwin.util.collections.primitive.readwrite.ReadWriteLockedObject2ObjectLinkedMap;
import de.invesdwin.util.concurrent.lock.strategy.DisabledLockingStrategy;
import it.unimi.dsi.fastutil.ints.Int2IntFunction;
import it.unimi.dsi.fastutil.longs.LongIterator;

@NotThreadSafe
public class ConcurrentTypedMapsTest {

    private static final Class<?>[] NUMERIC_MAPS = { ConcurrentInt2FloatMap.class, ConcurrentInt2IntMap.class,
            ConcurrentInt2LongMap.class, ConcurrentLong2FloatMap.class, ConcurrentLong2IntMap.class,
            ConcurrentLong2LongMap.class };
    private static final Class<?>[] OBJECT_TO_INT_MAP = { ConcurrentObject2IntMap.class };
    private static final Class<?>[] OBJECT_TO_DOUBLE_MAP = { ConcurrentObject2DoubleMap.class };
    private static final Class<?>[] OBJECT_TO_BOOLEAN_MAP = { ConcurrentObject2BooleanMap.class };
    private static final Class<?>[] OBJECT_MAPS = { ConcurrentObject2ObjectMap.class, ConcurrentInt2ObjectMap.class,
            ConcurrentLong2ObjectMap.class };

    @Test
    public void mutatorOverrideCensusAcrossAdaptedStripedAndLockedMaps() {
        for (final Class<?> type : NUMERIC_MAPS) {
            assertDeclared(type, "putIfAbsent", "replace", "computeIfAbsent", "computeIfAbsentNullable",
                    "computeIfPresent", "compute", "merge", "replaceAll");
        }
        assertDeclared(ConcurrentObject2LongMap.class, "putIfAbsent", "replace", "computeIfAbsent", "computeIfPresent",
                "compute", "merge", "replaceAll", "computeLongIfPresent", "computeLong", "mergeLong",
                "computeLongIfPresentTypedAtomic", "computeLongTypedAtomic", "mergeLongTypedAtomic",
                "mergeLongPrimitiveAtomic", "computeIfPresentJDKAtomic", "computeJDKAtomic", "mergeJDKAtomic",
                "object2LongEntrySet", "getLong", "removeLong");
        for (final Class<?> type : OBJECT_TO_INT_MAP) {
            assertDeclared(type, "putIfAbsent", "replace", "computeIfAbsent", "computeIfPresent", "compute", "merge",
                    "replaceAll", "computeIntIfPresent", "computeInt", "mergeInt", "computeIntIfPresentTypedAtomic",
                    "computeIntTypedAtomic", "mergeIntTypedAtomic", "mergeIntPrimitiveAtomic",
                    "computeIfPresentJDKAtomic", "computeJDKAtomic", "mergeJDKAtomic", "object2IntEntrySet",
                    "getInt", "removeInt");
        }
        for (final Class<?> type : OBJECT_TO_DOUBLE_MAP) {
            assertDeclared(type, "putIfAbsent", "replace", "computeIfAbsent", "computeIfPresent", "compute", "merge",
                    "replaceAll", "computeDoubleIfPresent", "computeDouble", "mergeDouble",
                    "computeDoubleIfPresentTypedAtomic", "computeDoubleTypedAtomic", "mergeDoubleTypedAtomic",
                    "mergeDoublePrimitiveAtomic", "computeIfPresentJDKAtomic", "computeJDKAtomic", "mergeJDKAtomic",
                    "object2DoubleEntrySet", "getDouble", "removeDouble");
        }
        for (final Class<?> type : OBJECT_TO_BOOLEAN_MAP) {
            assertDeclared(type, "putIfAbsent", "replace", "computeIfAbsent", "computeIfPresent", "compute", "merge",
                    "replaceAll", "computeBooleanIfPresent", "computeBoolean", "mergeBooleanTypedAtomic",
                    "computeBooleanIfPresentTypedAtomic", "computeBooleanTypedAtomic", "computeIfPresentJDKAtomic",
                    "computeJDKAtomic", "mergeJDKAtomic", "object2BooleanEntrySet", "getBoolean", "removeBoolean");
        }
        assertDeclared(ConcurrentInt2IntMap.class, "mergeInt");
        assertDeclared(ConcurrentInt2FloatMap.class, "mergeFloat");
        assertDeclared(ConcurrentInt2LongMap.class, "mergeLong");
        assertDeclared(ConcurrentLong2IntMap.class, "mergeInt");
        assertDeclared(ConcurrentLong2FloatMap.class, "mergeFloat");
        assertDeclared(ConcurrentLong2LongMap.class, "mergeLong");
        for (final Class<?> type : OBJECT_MAPS) {
            assertDeclared(type, "putIfAbsent", "replace", "computeIfAbsent", "computeIfPresent", "compute", "merge",
                    "replaceAll");
        }
        assertDeclared(StripedNonBlockingHashMap.class, "computeIfAbsent", "computeIfPresent", "compute", "merge");
        assertDeclared(StripedNonBlockingIdentityHashMap.class, "computeIfAbsent", "computeIfPresent", "compute",
                "merge");
        assertDeclared(StripedNonBlockingHashMapLong.class, "computeIfAbsent", "computeIfPresent", "compute", "merge");
        assertDeclared(ReadWriteLockedInt2IntMap.class, "computeIfAbsent", "computeIfAbsentNullable", "mergeInt");
        assertDeclared(ReadWriteLockedInt2ObjectMap.class, "computeIfAbsent", "computeIfPresent", "compute", "merge");
        assertDeclared(ReadWriteLockedInt2ObjectLinkedMap.class, "computeIfAbsent", "computeIfPresent", "compute",
                "merge");
        assertDeclared(ReadWriteLockedObject2ObjectLinkedMap.class, "computeIfAbsent", "computeIfPresent", "compute",
                "merge");
    }

    @Test
    public void numericDefaultSentinelEntriesArePresenceCountedAndBoxedJdkIsNullAware() {
        final ConcurrentInt2IntMap map = new ConcurrentInt2IntMap();
        map.putIfAbsent(1, 0); // defaultReturnValue stored as a real mapping
        Assertions.assertThat(map.size()).isEqualTo(1);
        Assertions.assertThat(map.containsKey(1)).isTrue();
        Assertions.assertThat(map.computeIfAbsent(1, key -> {
            throw new AssertionError("present default mapping must not invoke mapper");
        })).isEqualTo(0);
        map.put(1, 0);
        Assertions.assertThat(map.size()).isEqualTo(1);
        Assertions.assertThat(map.get(Integer.valueOf(1))).isEqualTo(Integer.valueOf(0));
        Assertions.assertThat(map.remove(Integer.valueOf(1))).isEqualTo(Integer.valueOf(0));
        Assertions.assertThat(map.size()).isEqualTo(0);
        Assertions.assertThat(map.containsKey(1)).isFalse();

        map.computeIfAbsent(2, key -> Integer.valueOf(0)); // mapper equality with default is still inserted
        Assertions.assertThat(map.containsKey(2)).isTrue();
        Assertions.assertThat(map.size()).isEqualTo(1);
        Assertions.assertThat(map.computeIfAbsentNullable(2, key -> null)).isEqualTo(0);
        Assertions.assertThat(map.containsKey(3)).isFalse();
        map.computeIfAbsentNullable(3, key -> Integer.valueOf(0));
        Assertions.assertThat(map.containsKey(3)).isTrue();
        Assertions.assertThat(map.size()).isEqualTo(2);

        final boolean[] called = new boolean[1];
        final Int2IntFunction absentMapper = new Int2IntFunction() {
            @Override
            public int get(final int key) {
                called[0] = true;
                return 1;
            }

            @Override
            public boolean containsKey(final int key) {
                return false;
            }
        };
        Assertions.assertThat(map.computeIfAbsent(4, absentMapper)).isEqualTo(0);
        Assertions.assertThat(called[0]).isFalse();
        Assertions.assertThat(map.containsKey(4)).isFalse();

        // JDK boxed overloads use null for absence and allow computed default values to be real non-null integers.
        Assertions.assertThat(map.putIfAbsent(Integer.valueOf(10), Integer.valueOf(0))).isNull();
        Assertions.assertThat(map.get(Integer.valueOf(10))).isEqualTo(Integer.valueOf(0));
        Assertions.assertThat(map.putIfAbsent(Integer.valueOf(10), Integer.valueOf(7))).isEqualTo(Integer.valueOf(0));
        Assertions.assertThat(map.size()).isEqualTo(3);
        Assertions.assertThat(map.computeIfAbsent(Integer.valueOf(11), key -> null)).isNull();
        Assertions.assertThat(map.containsKey(11)).isFalse();
        Assertions.assertThat(map.computeIfAbsent(Integer.valueOf(11), key -> Integer.valueOf(0)))
                .isEqualTo(Integer.valueOf(0));
        Assertions.assertThat(map.containsKey(11)).isTrue();
        Assertions.assertThat(map.computeIfPresent(Integer.valueOf(12), (key, old) -> 1)).isNull();
        map.put(Integer.valueOf(12), Integer.valueOf(0));
        Assertions.assertThat(map.computeIfPresent(Integer.valueOf(12), (key, old) -> old + 3))
                .isEqualTo(Integer.valueOf(3));
        Assertions.assertThat(map.merge(Integer.valueOf(12), Integer.valueOf(2), (old, value) -> null)).isNull();
        Assertions.assertThat(map.containsKey(12)).isFalse();
        Assertions.assertThat(map.merge(Integer.valueOf(12), Integer.valueOf(2), Integer::sum))
                .isEqualTo(Integer.valueOf(2));

        // typed merge/mergeInt delete and default-return contracts stay separate from JDK boxed null returns.
        map.put(20, 0);
        Assertions.assertThat(map.merge(20, 1, (old, value) -> null)).isEqualTo(0);
        Assertions.assertThat(map.containsKey(20)).isFalse();
        map.merge(21, 0, Integer::sum);
        Assertions.assertThat(map.containsKey(21)).isTrue();
        Assertions.assertThat(map.mergeInt(21, 2, Integer::sum)).isEqualTo(2);
        map.mergeInt(22, 0, Integer::sum);
        Assertions.assertThat(map.containsKey(22)).isTrue();
        Assertions.assertThat(map.sizeForced()).isEqualTo(map.size());
    }

    @Test
    public void objectNullAndCustomDefaultEntriesArePresenceCounted() {
        final ConcurrentObject2ObjectMap<String, Object> map = new ConcurrentObject2ObjectMap<>(4, 32, 0.75f);
        map.put("null", null);
        Assertions.assertThat(map.size()).isEqualTo(1);
        Assertions.assertThat(map.putIfAbsent("null", "other")).isNull();
        Assertions.assertThat(map.containsKey("null")).isTrue();
        Assertions.assertThat(map.get("null")).isNull();
        Assertions.assertThat(map.size()).isEqualTo(1);
        Assertions.assertThat(map.replace("null", null, "replaced")).isTrue();
        Assertions.assertThat(map.get("null")).isEqualTo("replaced");

        map.computeIfAbsent("computed-null", key -> null);
        Assertions.assertThat(map.containsKey("computed-null")).isTrue();
        Assertions.assertThat(map.get("computed-null")).isNull();
        Assertions.assertThat(map.size()).isEqualTo(2);
        final boolean[] bypass = new boolean[1];
        final it.unimi.dsi.fastutil.objects.Object2ObjectFunction<Object, Object> absentObjectMapper = new it.unimi.dsi.fastutil.objects.Object2ObjectFunction<Object, Object>() {
            @Override
            public Object get(final Object key) {
                bypass[0] = true;
                return "unused";
            }

            @Override
            public boolean containsKey(final Object key) {
                return false;
            }
        };
        Assertions.assertThat(map.computeIfAbsent("bypass", absentObjectMapper)).isNull();
        Assertions.assertThat(bypass[0]).isFalse();
        Assertions.assertThat(map.containsKey("bypass")).isFalse();

        final ConcurrentObject2ObjectMap<String, Object> customDefault = new ConcurrentObject2ObjectMap<>(4, 32, 0.75f,
                "MISSING");
        customDefault.put("key", "MISSING");
        Assertions.assertThat(customDefault.size()).isEqualTo(1);
        Assertions.assertThat(customDefault.putIfAbsent("key", "value")).isEqualTo("MISSING");
        Assertions.assertThat(customDefault.get("key")).isEqualTo("MISSING");
        Assertions.assertThat(customDefault.size()).isEqualTo(1);
        customDefault.put("null-value", null);
        Assertions.assertThat(customDefault.size()).isEqualTo(2);
        Assertions.assertThat(customDefault.keySet().remove("null-value")).isTrue();
        Assertions.assertThat(customDefault.size()).isEqualTo(1);

        final ConcurrentInt2ObjectMap<String> intObject = new ConcurrentInt2ObjectMap<>(4, 32, 0.75f, null);
        intObject.put(1, null);
        Assertions.assertThat(intObject.size()).isEqualTo(1);
        Assertions.assertThat(intObject.putIfAbsent(1, "x")).isNull();
        Assertions.assertThat(intObject.get(1)).isNull();
        Assertions.assertThat(intObject.size()).isEqualTo(1);
        Assertions.assertThat(intObject.remove(1)).isNull();
        Assertions.assertThat(intObject.size()).isEqualTo(0);

        final ConcurrentObject2LongMap<String> longMap = new ConcurrentObject2LongMap<>(4, 32, 0.75f);
        longMap.put("zero", 0L);
        Assertions.assertThat(longMap.size()).isEqualTo(1);
        Assertions.assertThat(longMap.putIfAbsent("zero", Long.valueOf(9L))).isEqualTo(Long.valueOf(0L));
        Assertions.assertThat(longMap.size()).isEqualTo(1);
        Assertions.assertThat(longMap.removeLong("zero")).isEqualTo(0L);
        Assertions.assertThat(longMap.size()).isEqualTo(0);
        Assertions.assertThat(longMap.get("zero")).isNull();

        final ConcurrentObject2IntMap<String> intMap = new ConcurrentObject2IntMap<>(4, 32, 0.75f);
        intMap.put("zero", 0);
        Assertions.assertThat(intMap.size()).isEqualTo(1);
        Assertions.assertThat(intMap.containsKey("zero")).isTrue();
        Assertions.assertThat(intMap.putIfAbsent("zero", 9)).isEqualTo(0);
        Assertions.assertThat(intMap.size()).isEqualTo(1);
        Assertions.assertThat(intMap.removeInt("zero")).isEqualTo(0);
        Assertions.assertThat(intMap.size()).isEqualTo(0);
        Assertions.assertThat(intMap.get("zero")).isNull();

        final ConcurrentObject2DoubleMap<String> doubleMap = new ConcurrentObject2DoubleMap<>(4, 32, 0.75f);
        doubleMap.put("zero", 0d);
        Assertions.assertThat(doubleMap.size()).isEqualTo(1);
        Assertions.assertThat(doubleMap.containsKey("zero")).isTrue();
        Assertions.assertThat(doubleMap.putIfAbsent("zero", 9d)).isEqualTo(0d);
        Assertions.assertThat(doubleMap.size()).isEqualTo(1);
        Assertions.assertThat(doubleMap.removeDouble("zero")).isEqualTo(0d);
        Assertions.assertThat(doubleMap.size()).isEqualTo(0);
        Assertions.assertThat(doubleMap.get("zero")).isNull();

        final ConcurrentObject2BooleanMap<String> booleanMap = new ConcurrentObject2BooleanMap<>(4, 32, 0.75f);
        booleanMap.put("false", false);
        Assertions.assertThat(booleanMap.size()).isEqualTo(1);
        Assertions.assertThat(booleanMap.containsKey("false")).isTrue();
        Assertions.assertThat(booleanMap.putIfAbsent("false", true)).isFalse();
        Assertions.assertThat(booleanMap.size()).isEqualTo(1);
        Assertions.assertThat(booleanMap.removeBoolean("false")).isFalse();
        Assertions.assertThat(booleanMap.size()).isEqualTo(0);
        Assertions.assertThat(booleanMap.get("false")).isNull();
    }

    @Test
    public void mutableViewsAndGuardedIteratorRemoval() {
        final ConcurrentInt2IntMap intMap = new ConcurrentInt2IntMap();
        intMap.put(1, 2);
        Assertions.assertThat(intMap.keySet().remove(Integer.valueOf(1))).isTrue();
        Assertions.assertThat(intMap.size()).isEqualTo(0);
        intMap.put(3, 0);
        Assertions.assertThat(intMap.values().remove(Integer.valueOf(0))).isTrue();
        Assertions.assertThat(intMap.size()).isEqualTo(0);
        intMap.put(4, 4);
        Assertions.assertThat(intMap.entrySet()
                .remove(new SimpleImmutableEntry<Integer, Integer>(Integer.valueOf(4), Integer.valueOf(4)))).isTrue();
        Assertions.assertThat(intMap.size()).isEqualTo(0);

        final ConcurrentObject2ObjectMap<String, Object> objectMap = new ConcurrentObject2ObjectMap<>();
        objectMap.put("a", null);
        objectMap.put("b", "v");
        Assertions.assertThat(objectMap.values().remove((Object) null)).isTrue();
        Assertions.assertThat(objectMap.containsKey("a")).isFalse();
        Assertions.assertThat(objectMap.values().removeIf(value -> "v".equals(value))).isTrue();
        Assertions.assertThat(objectMap.containsKey("b")).isFalse();
        objectMap.put("c", null);
        Assertions.assertThat(objectMap.entrySet()
                .remove(new AbstractMap.SimpleImmutableEntry<>("c", null))).isTrue();
        Assertions.assertThat(objectMap.size()).isEqualTo(0);

        objectMap.put("x", 1);
        final java.util.Iterator<Entry<String, Object>> iterator = objectMap.entrySet().iterator();
        assertIllegalState(iterator::remove);
        Assertions.assertThat(iterator.next().getKey()).isEqualTo("x");
        iterator.remove();
        assertIllegalState(iterator::remove);
        Assertions.assertThat(objectMap.size()).isEqualTo(0);
    }

    @Test
    public void concurrentMergeIntRetriesAndRecursiveComputeCallbacksRunOutsideLocks() throws Exception {
        final ConcurrentInt2IntMap map = new ConcurrentInt2IntMap();
        final int threads = 4;
        final int iterations = 100;
        final CountDownLatch start = new CountDownLatch(threads);
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final Thread[] workers = new Thread[threads];
        for (int t = 0; t < threads; t++) {
            workers[t] = new Thread(() -> {
                start.countDown();
                try {
                    Assertions.checkTrue(start.await(10L, TimeUnit.SECONDS), "start latch timed out");
                    for (int i = 0; i < iterations; i++) {
                        map.mergeInt(1, 1, Integer::sum);
                    }
                } catch (final Throwable e) {
                    failure.compareAndSet(null, e);
                }
            }, "merge-int-" + t);
            workers[t].start();
        }
        for (final Thread worker : workers) {
            worker.join(10_000);
            Assertions.assertThat(worker.isAlive()).isFalse();
        }
        Assertions.assertThat(failure.get()).isNull();
        Assertions.assertThat(map.get(1)).isEqualTo(threads * iterations);
        Assertions.assertThat(map.size()).isEqualTo(1);

        map.put(10, 10);
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final AtomicInteger calls = new AtomicInteger();
        final AtomicInteger secondObserved = new AtomicInteger(-1);
        final AtomicReference<Integer> returned = new AtomicReference<>();
        final Thread computeThread = new Thread(() -> {
            returned.set(map.computeIfPresent(10, (key, old) -> {
                final int call = calls.getAndIncrement();
                if (call == 0) {
                    entered.countDown();
                    try {
                        Assertions.checkTrue(release.await(10L, TimeUnit.SECONDS), "release latch timed out");
                    } catch (final InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    return 100;
                }
                secondObserved.set(old);
                return old + 1;
            }));
        }, "compute-retry");
        computeThread.start();
        Assertions.checkTrue(entered.await(10_000, TimeUnit.MILLISECONDS), "callback did not start");
        map.put(10, 5);
        release.countDown();
        computeThread.join(10_000);
        Assertions.assertThat(computeThread.isAlive()).isFalse();
        Assertions.assertThat(calls.get()).isEqualTo(2);
        Assertions.assertThat(secondObserved.get()).isEqualTo(5);
        Assertions.assertThat(returned.get()).isEqualTo(6);
        Assertions.assertThat(map.get(10)).isEqualTo(6);

        final ConcurrentObject2ObjectMap<String, String> nested = new ConcurrentObject2ObjectMap<>();
        final String outer = nested.computeIfAbsent("outer", key -> nested.computeIfAbsent("inner", innerKey -> "value"));
        Assertions.assertThat(outer).isEqualTo("value");
        Assertions.assertThat(nested.get("inner")).isEqualTo("value");
    }

    @Test
    public void clearKeepsAccountingConsistentWithLiveStripes() throws Exception {
        final ConcurrentInt2IntMap map = new ConcurrentInt2IntMap(16, 32, 0.75f);
        final int threads = 4;
        final int iterations = 400;
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final Thread[] workers = new Thread[threads];
        for (int t = 0; t < threads; t++) {
            final int threadId = t;
            workers[t] = new Thread(() -> {
                try {
                    for (int i = 0; i < iterations; i++) {
                        final int key = (threadId * 31 + i) & 63;
                        if ((i & 7) == 0) {
                            map.clear();
                        } else if ((i & 1) == 0) {
                            map.put(key, i);
                        } else {
                            map.remove(key);
                        }
                    }
                } catch (final Throwable e) {
                    failure.compareAndSet(null, e);
                }
            });
            workers[t].start();
        }
        for (final Thread worker : workers) {
            worker.join(10_000);
            Assertions.assertThat(worker.isAlive()).isFalse();
        }
        Assertions.assertThat(failure.get()).isNull();
        Assertions.assertThat(map.size()).isEqualTo(map.sizeForced());
        map.clear();
        Assertions.assertThat(map.isEmpty()).isTrue();
        Assertions.assertThat(map.sizeForced()).isEqualTo(0);
    }

    @Test
    public void disabledLockingStrategySkipsUnlockWhenNoLockWasHeld() {
        final PrimitiveConcurrentMapConfig config = new PrimitiveConcurrentMapConfig();
        config.setConcurrencyLevel(4);
        config.setLockingStrategy(DisabledLockingStrategy.INSTANCE);
        final ConcurrentInt2IntMap map = new ConcurrentInt2IntMap(config);
        Assertions.assertThat(map.putIfAbsent(1, 2)).isEqualTo(0);
        Assertions.assertThat(map.computeIfAbsent(1, key -> 3)).isEqualTo(2);
        Assertions.assertThat(map.mergeInt(1, 4, Integer::sum)).isEqualTo(6);
        Assertions.assertThat(map.computeIfPresent(1, (key, old) -> old + 1)).isEqualTo(7);
        Assertions.assertThat(map.remove(1, 7)).isTrue();
        Assertions.assertThat(map.size()).isEqualTo(0);
        map.put(2, 3);
        map.clear();
        Assertions.assertThat(map.isEmpty()).isTrue();
    }

    @Test
    public void stripedMapsImplementComputeMergeAndBoxedIteratorRemoval() {
        final StripedNonBlockingHashMap<String, Integer> map = new StripedNonBlockingHashMap<>();
        map.put("k", 1);
        Assertions.assertThat(map.computeIfPresent("k", (key, old) -> old + 1)).isEqualTo(2);
        Assertions.assertThat(map.compute("absent", (key, old) -> old == null ? 3 : -1)).isEqualTo(3);
        Assertions.assertThat(map.compute("absent-delete", (key, old) -> old == null ? 4 : null))
                .isEqualTo(4);
        Assertions.assertThat(map.merge("merged", 2, Integer::sum)).isEqualTo(2);
        Assertions.assertThat(map.merge("merged", 2, Integer::sum)).isEqualTo(4);
        Assertions.assertThat(map.merge("merged", 1, (old, value) -> null)).isNull();
        Assertions.assertThat(map.containsKey("merged")).isFalse();
        Assertions.assertThat(map.computeIfAbsent("computed", key -> 5)).isEqualTo(5);
        final Map.Entry<String, Integer> entry = map.object2ObjectEntrySet().iterator().next();
        Assertions.assertThat(entry).isNotNull();

        final StripedNonBlockingHashMapLong<String> longMap = new StripedNonBlockingHashMapLong<>();
        longMap.put(7L, "seven");
        final LongIterator iterator = longMap.keySet().iterator();
        final Long boxedKey = iterator.next();
        Assertions.assertThat(boxedKey).isEqualTo(Long.valueOf(7L));
        iterator.remove();
        Assertions.assertThat(longMap.containsKey(7L)).isFalse();
        Assertions.assertThat(longMap.computeIfPresent(8L, (key, old) -> old)).isNull();
        Assertions.assertThat(longMap.merge(8L, "eight", (old, value) -> old + value)).isEqualTo("eight");
        Assertions.assertThat(longMap.compute(8L, (key, old) -> old == null ? "none" : null)).isNull();
        Assertions.assertThat(longMap.containsKey(8L)).isFalse();
    }

    @Test
    public void readWriteLockedCallbacksReleaseWriteLockAndEntrySnapshotIsImmutable() throws Exception {
        final ReadWriteLockedInt2IntMap map = new ReadWriteLockedInt2IntMap();
        map.put(1, 2);
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch readerDone = new CountDownLatch(1);
        final AtomicInteger readerValue = new AtomicInteger(-1);
        final Thread computeThread = new Thread(() -> map.computeIfAbsent(9, key -> {
            entered.countDown();
            try {
                Assertions.checkTrue(readerDone.await(10L, TimeUnit.SECONDS),
                        "reader could not acquire the read lock during the callback");
            } catch (final InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return 3;
        }), "rw-compute");
        final Thread readerThread = new Thread(() -> {
            try {
                Assertions.checkTrue(entered.await(10L, TimeUnit.SECONDS), "callback did not start");
                readerValue.set(map.get(1));
            } catch (final InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                readerDone.countDown();
            }
        }, "rw-read");
        computeThread.start();
        readerThread.start();
        computeThread.join(10_000);
        readerThread.join(10_000);
        Assertions.assertThat(computeThread.isAlive()).isFalse();
        Assertions.assertThat(readerThread.isAlive()).isFalse();
        Assertions.assertThat(readerValue.get()).isEqualTo(2);
        Assertions.assertThat(map.get(9)).isEqualTo(3);

        final Set<it.unimi.dsi.fastutil.ints.Int2IntMap.Entry> entries = map.int2IntEntrySet();
        Assertions.assertThat(entries).hasSize(2);
        try {
            entries.iterator().next().setValue(99);
            Assertions.fail("snapshot entries must reject setValue");
        } catch (final UnsupportedOperationException expected) {
            // expected
        }
        map.put(1, 4);
        final java.util.Iterator<it.unimi.dsi.fastutil.ints.Int2IntMap.Entry> snapshotIterator = entries.iterator();
        Assertions.assertThat(snapshotIterator.next().getIntKey()).isNotEqualTo(0);
        boolean snapshotSawKeyOne = false;
        for (final it.unimi.dsi.fastutil.ints.Int2IntMap.Entry snapshotEntry : entries) {
            if (snapshotEntry.getIntKey() == 1) {
                snapshotSawKeyOne = true;
                Assertions.assertThat(snapshotEntry.getIntValue()).isEqualTo(2);
            }
        }
        Assertions.assertThat(snapshotSawKeyOne).isTrue();
    }

    @Test
    public void synchronizedTypedMapsCoverOperatorAndAliasOverloadsWithOneMonitor() throws Exception {
        final IPrimitiveLockCollectionFactory factory = IPrimitiveLockCollectionFactory.getInstance(true, false);
        final it.unimi.dsi.fastutil.ints.Int2IntMap intInt = factory.newInt2IntMap(32, 0.75f, 4);
        Assertions.assertThat(intInt.mergeInt(1, 2, (old, value) -> old + value)).isEqualTo(2);
        Assertions.assertThat(intInt.mergeInt(1, 3, (old, value) -> old + value)).isEqualTo(5);
        Assertions.assertThat(intInt.computeIfAbsentNullable(2, key -> null))
                .isEqualTo(ConcurrentInt2IntMap.DEFAULT_VALUE);
        Assertions.assertThat(intInt.computeIfAbsent(2, key -> 0)).isEqualTo(0);
        Assertions.assertThat(intInt.computeIfAbsentNullable(2, key -> null)).isEqualTo(0);

        final it.unimi.dsi.fastutil.ints.Int2FloatMap intFloat = factory.newInt2FloatMap(32, 0.75f, 4);
        Assertions.assertThat(intFloat.mergeFloat(1, 2f, (old, value) -> old + value)).isEqualTo(2f);
        Assertions.assertThat(intFloat.mergeFloat(1, 3f, (old, value) -> old + value)).isEqualTo(5f);
        Assertions.assertThat(intFloat.mergeFloat(1, 2.0f, (java.util.function.DoubleBinaryOperator) (doubleValue, value) -> 0d)).isEqualTo(0f);

        final it.unimi.dsi.fastutil.longs.Long2IntMap longInt = factory.newLong2IntMap(32, 0.75f, 4);
        Assertions.assertThat(longInt.mergeInt(1L, 2, (old, value) -> old + value)).isEqualTo(2);
        Assertions.assertThat(longInt.mergeInt(1L, 3, (old, value) -> old + value)).isEqualTo(5);

        final it.unimi.dsi.fastutil.longs.Long2LongMap longLong = factory.newLong2LongMap(32, 0.75f, 4);
        Assertions.assertThat(longLong.mergeLong(1L, 2L, (old, value) -> old + value)).isEqualTo(2L);
        Assertions.assertThat(longLong.mergeLong(1L, 3L, (old, value) -> old + value)).isEqualTo(5L);

        final it.unimi.dsi.fastutil.objects.Object2LongMap<String> objectLong = factory
                .newObject2LongMap(32, 0.75f, 4);
        Assertions.assertThat(objectLong.computeLongIfAbsent("a", key -> 4L)).isEqualTo(4L);
        Assertions.assertThat(objectLong.computeLongIfAbsentPartial("a", key -> 5L)).isEqualTo(4L);
        Assertions.assertThat(objectLong.mergeLong("a", 2L, (old, value) -> old / value)).isEqualTo(2L);
        Assertions.assertThat(objectLong.mergeLong("a", 2L, (old, value) -> old + value)).isEqualTo(4L);
        Assertions.assertThat(objectLong.mergeLong("a", 2L, (Long old, Long value) -> old.longValue() * value.longValue()))
                .isEqualTo(8L);

        final it.unimi.dsi.fastutil.objects.Object2IntMap<String> objectInt = factory.newObject2IntMap(32, 0.75f, 4);
        Assertions.assertThat(objectInt.computeIntIfAbsent("a", key -> 4)).isEqualTo(4);
        Assertions.assertThat(objectInt.computeIntIfAbsentPartial("a", key -> 5)).isEqualTo(4);
        Assertions.assertThat(objectInt.mergeInt("a", 2, (old, value) -> old / value)).isEqualTo(2);
        Assertions.assertThat(objectInt.mergeInt("a", 2, (old, value) -> old + value)).isEqualTo(4);
        Assertions.assertThat(objectInt.mergeInt("a", 2, (Integer old, Integer value) -> old.intValue() * value.intValue()))
                .isEqualTo(8);

        final it.unimi.dsi.fastutil.objects.Object2DoubleMap<String> objectDouble = factory
                .newObject2DoubleMap(32, 0.75f, 4);
        Assertions.assertThat(objectDouble.computeDoubleIfAbsent("a", key -> 4d)).isEqualTo(4d);
        Assertions.assertThat(objectDouble.computeDoubleIfAbsentPartial("a", key -> 5d)).isEqualTo(4d);
        Assertions.assertThat(objectDouble.mergeDouble("a", 2d, (old, value) -> old / value)).isEqualTo(2d);
        Assertions.assertThat(objectDouble.mergeDouble("a", 2d, (old, value) -> old + value)).isEqualTo(4d);
        Assertions.assertThat(objectDouble.mergeDouble("a", 2d, (Double old, Double value) -> old.doubleValue() * value.doubleValue()))
                .isEqualTo(8d);

        final it.unimi.dsi.fastutil.objects.Object2BooleanMap<String> objectBoolean = factory
                .newObject2BooleanMap(32, 0.75f, 4);
        Assertions.assertThat(objectBoolean.computeBooleanIfAbsent("a", key -> true)).isTrue();
        Assertions.assertThat(objectBoolean.computeBooleanIfAbsent("a", key -> false)).isTrue();
        Assertions.assertThat(objectBoolean.computeBooleanIfAbsentPartial("a", key -> false)).isTrue();
        Assertions.assertThat(objectBoolean.merge("b", true, (old, value) -> old && value)).isTrue();
        Assertions.assertThat(objectBoolean.merge("b", false, (old, value) -> old && value)).isFalse();
        Assertions.assertThat(objectBoolean.containsKey("b")).isTrue();
        Assertions.assertThat(objectBoolean.computeBooleanIfAbsent("c", key -> false)).isFalse();
        Assertions.assertThat(objectBoolean.containsKey("c")).isTrue();
        Assertions.assertThat(objectBoolean.getBoolean("c")).isFalse();
        Assertions.assertThat(objectBoolean.removeBoolean("c")).isFalse();
        Assertions.assertThat(objectBoolean.containsKey("c")).isFalse();

        // callback runs outside the monitor and publication is still one atomic winner
        final it.unimi.dsi.fastutil.objects.Object2ObjectMap<String, Object> low = factory
                .newObject2ObjectMap(32, 0.75f, 4);
        final Object outer = low.computeIfAbsent("outer", key -> low.computeIfAbsent("inner", innerKey -> "winner"));
        Assertions.assertThat(outer).isEqualTo("winner");
        Assertions.assertThat(low.get("inner")).isEqualTo("winner");
    }

    @Test
    public void leastRecentlyAddedJdkMutatorsKeepOrderingConsistent() {
        final ConcurrentArrayLeastRecentlyAddedMap<String, String> map = new ConcurrentArrayLeastRecentlyAddedMap<>(4);
        map.put("a", "1");
        map.put("b", "2");
        Assertions.assertThat(map.replace("a", "1", "3")).isTrue();
        Assertions.assertThat(map.replace("a", "1", "4")).isFalse();
        Assertions.assertThat(map.replace("b", "22")).isEqualTo("2");
        Assertions.assertThat(map.putIfAbsent("c", "3")).isNull();
        map.replaceAll((key, old) -> old + "!");
        Assertions.assertThat(map.get("a")).isEqualTo("3!");
        Assertions.assertThat(map.computeIfAbsent("d", key -> "4")).isEqualTo("4");
        Assertions.assertThat(map.computeIfPresent("d", (key, old) -> old + "x")).isEqualTo("4x");
        Assertions.assertThat(map.compute("d", (key, old) -> null)).isNull();
        Assertions.assertThat(map.containsKey("d")).isFalse();
        Assertions.assertThat(map.merge("e", "5", (old, value) -> old + value)).isEqualTo("5");
        Assertions.assertThat(map.remove("a", "3!")).isTrue();
        Assertions.assertThat(map.size()).isEqualTo(3);
        map.put("f", "6");
        Assertions.assertThat(map.size()).isEqualTo(4);
    }

    private static void assertDeclared(final Class<?> type, final String... names) {
        final List<String> declared = new ArrayList<>();
        for (final java.lang.reflect.Method method : type.getDeclaredMethods()) {
            declared.add(method.getName());
        }
        for (final String name : names) {
            Assertions.assertThat(declared.contains(name))
                    .as(type.getSimpleName() + " must declare " + name)
                    .isTrue();
        }
    }

    private static void assertIllegalState(final Runnable runnable) {
        try {
            runnable.run();
            Assertions.fail("expected IllegalStateException");
        } catch (final IllegalStateException expected) {
            // expected
        }
    }

}
