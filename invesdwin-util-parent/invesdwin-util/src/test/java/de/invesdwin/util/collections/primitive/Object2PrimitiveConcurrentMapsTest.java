package de.invesdwin.util.collections.primitive;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2BooleanMap;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2DoubleMap;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2IntMap;
import de.invesdwin.util.collections.primitive.objkey.entry.ImmutableObject2BooleanEntry;
import de.invesdwin.util.collections.primitive.objkey.entry.ImmutableObject2DoubleEntry;
import de.invesdwin.util.collections.primitive.objkey.entry.ImmutableObject2IntEntry;
import de.invesdwin.util.collections.primitive.objkey.entry.NodeImmutableObject2BooleanEntry;
import de.invesdwin.util.collections.primitive.objkey.entry.NodeImmutableObject2DoubleEntry;
import de.invesdwin.util.collections.primitive.objkey.entry.NodeImmutableObject2IntEntry;

@NotThreadSafe
public class Object2PrimitiveConcurrentMapsTest {

    @Test
    public void intMapTypedAndJdkAtomicMutatorsKeepPresenceSemantics() {
        final ConcurrentObject2IntMap<String> map = new ConcurrentObject2IntMap<>();
        map.put("zero", 0);
        Assertions.assertThat(map.size()).isEqualTo(1);
        Assertions.assertThat(map.containsKey("zero")).isTrue();
        Assertions.assertThat(map.containsValue(0)).isTrue();
        Assertions.assertThat(map.containsValue(1)).isFalse();
        Assertions.assertThat(map.computeIntIfPresentTypedAtomic("zero", (key, old) -> old + 1))
                .isEqualTo(Integer.valueOf(1));
        Assertions.assertThat(map.getInt("zero")).isEqualTo(1);
        Assertions.assertThat(map.computeIntTypedAtomic("absent", (key, old) -> old == null ? 3 : old + 1))
                .isEqualTo(Integer.valueOf(3));
        Assertions.assertThat(map.getInt("absent")).isEqualTo(3);
        Assertions.assertThat(map.computeIntIfPresentTypedAtomic("missing", (key, old) -> {
            throw new AssertionError("absent callback must not run");
        })).isNull();

        Assertions.assertThat(map.mergeIntTypedAtomic("zero", 2, (old, value) -> null)).isNull();
        Assertions.assertThat(map.containsKey("zero")).isFalse();
        Assertions.assertThat(map.containsValue(0)).isFalse();
        Assertions.assertThat(map.mergeIntTypedAtomic("zero", 2, (old, value) -> old + value))
                .isEqualTo(Integer.valueOf(2));
        Assertions.assertThat(map.getInt("zero")).isEqualTo(2);
        Assertions.assertThat(map.mergeIntPrimitiveAtomic("zero", 3, Integer::sum)).isEqualTo(5);
        Assertions.assertThat(map.getInt("zero")).isEqualTo(5);

        Assertions.assertThat(map.putIfAbsent("zero-boxed", Integer.valueOf(0))).isNull();
        Assertions.assertThat(map.containsKey("zero-boxed")).isTrue();
        Assertions.assertThat(map.putIfAbsent("zero-boxed", Integer.valueOf(9)))
                .isEqualTo(Integer.valueOf(0));
        Assertions.assertThat(map.size()).isEqualTo(map.sizeForced());
        Assertions.assertThat(map.get("zero")).isEqualTo(Integer.valueOf(5));
        Assertions.assertThat(map.get("missing")).isNull();

        map.put("jdk", 7);
        Assertions.assertThat(map.computeIfPresentJDKAtomic("jdk", (key, old) -> old + 2))
                .isEqualTo(Integer.valueOf(9));
        Assertions.assertThat(map.computeJDKAtomic("jdk", (key, old) -> null)).isNull();
        Assertions.assertThat(map.containsKey("jdk")).isFalse();
        Assertions.assertThat(map.computeJDKAtomic("fresh", (key, old) -> Integer.valueOf(0)))
                .isEqualTo(Integer.valueOf(0));
        Assertions.assertThat(map.containsKey("fresh")).isTrue();
        Assertions.assertThat(map.mergeJDKAtomic("jdk", Integer.valueOf(4), (old, value) -> null))
                .isEqualTo(Integer.valueOf(4));
        Assertions.assertThat(map.containsKey("jdk")).isTrue();
        Assertions.assertThat(map.mergeJDKAtomic("jdk", Integer.valueOf(5), (old, value) -> null)).isNull();
        Assertions.assertThat(map.containsKey("jdk")).isFalse();
        Assertions.assertThat(map.size()).isEqualTo(map.sizeForced());
    }

    @Test
    public void doubleMapTypedAndJdkAtomicMutatorsKeepNaNAndZeroAsPresent() {
        final ConcurrentObject2DoubleMap<String> map = new ConcurrentObject2DoubleMap<>();
        map.put("nan", Double.NaN);
        Assertions.assertThat(map.size()).isEqualTo(1);
        Assertions.assertThat(map.containsKey("nan")).isTrue();
        Assertions.assertThat(Double.isNaN(map.getDouble("nan"))).isTrue();
        Assertions.assertThat(Double.isNaN(map.get("nan").doubleValue())).isTrue();
        Assertions.assertThat(map.containsValue(Double.NaN)).isTrue();

        map.put("zero", 0d);
        Assertions.assertThat(map.size()).isEqualTo(2);
        map.put("zero", 0d);
        Assertions.assertThat(map.size()).isEqualTo(2);
        Assertions.assertThat(map.putIfAbsent("zero", 9d)).isEqualTo(0d);
        Assertions.assertThat(map.containsValue(0d)).isTrue();
        Assertions.assertThat(map.mergeDoubleTypedAtomic("zero", 2d, (old, value) -> old + value))
                .isEqualTo(Double.valueOf(2d));
        Assertions.assertThat(map.getDouble("zero")).isEqualTo(2d);
        Assertions.assertThat(map.mergeDoubleTypedAtomic("zero", 2d, (old, value) -> null)).isNull();
        Assertions.assertThat(map.containsKey("zero")).isFalse();
        Assertions.assertThat(map.containsValue(0d)).isFalse();
        Assertions.assertThat(
                Double.isNaN(map.mergeDoublePrimitiveAtomic("nan-merge", Double.NaN, (old, value) -> value)))
                .isTrue();
        Assertions.assertThat(Double.isNaN(map.getDouble("nan-merge"))).isTrue();
        Assertions.assertThat(
                Double.isNaN(map.mergeDoublePrimitiveAtomic("nan-merge", 1d, (old, value) -> old + value)))
                .isTrue();
        Assertions.assertThat(Double.isNaN(map.getDouble("nan-merge"))).isTrue();

        Assertions.assertThat(map.putIfAbsent("zero-boxed", Double.valueOf(0d))).isNull();
        Assertions.assertThat(map.containsKey("zero-boxed")).isTrue();
        Assertions.assertThat(map.putIfAbsent("zero-boxed", Double.valueOf(9d)))
                .isEqualTo(Double.valueOf(0d));
        Assertions.assertThat(map.get("missing")).isNull();
        Assertions.assertThat(map.get("nan-merge")).isNaN();
        Assertions.assertThat(map.size()).isEqualTo(map.sizeForced());

        map.put("jdk", 7d);
        Assertions.assertThat(map.computeIfPresentJDKAtomic("jdk", (key, old) -> old + 2d))
                .isEqualTo(Double.valueOf(9d));
        Assertions.assertThat(map.computeJDKAtomic("jdk", (key, old) -> null)).isNull();
        Assertions.assertThat(map.containsKey("jdk")).isFalse();
        Assertions.assertThat(map.computeJDKAtomic("fresh", (key, old) -> Double.valueOf(0d)))
                .isEqualTo(Double.valueOf(0d));
        Assertions.assertThat(map.containsKey("fresh")).isTrue();
        Assertions.assertThat(map.mergeJDKAtomic("jdk", Double.valueOf(4d), (old, value) -> null))
                .isEqualTo(Double.valueOf(4d));
        Assertions.assertThat(map.containsKey("jdk")).isTrue();
        Assertions.assertThat(map.mergeJDKAtomic("jdk", Double.valueOf(5d), (old, value) -> null)).isNull();
        Assertions.assertThat(map.containsKey("jdk")).isFalse();
        Assertions.assertThat(map.size()).isEqualTo(map.sizeForced());
    }

    @Test
    public void booleanMapTypedAndJdkAtomicMutatorsKeepFalseAsPresent() {
        final ConcurrentObject2BooleanMap<String> map = new ConcurrentObject2BooleanMap<>();
        map.put("false", false);
        Assertions.assertThat(map.size()).isEqualTo(1);
        Assertions.assertThat(map.containsKey("false")).isTrue();
        Assertions.assertThat(map.getBoolean("false")).isFalse();
        Assertions.assertThat(map.get("false")).isEqualTo(Boolean.FALSE);
        Assertions.assertThat(map.get("missing")).isNull();
        Assertions.assertThat(map.putIfAbsent("false", true)).isFalse();
        Assertions.assertThat(map.size()).isEqualTo(1);
        Assertions.assertThat(map.putIfAbsent("false-boxed", Boolean.FALSE)).isNull();
        Assertions.assertThat(map.containsKey("false-boxed")).isTrue();
        Assertions.assertThat(map.putIfAbsent("false-boxed", Boolean.TRUE))
                .isEqualTo(Boolean.FALSE);
        Assertions.assertThat(map.containsValue(false)).isTrue();
        Assertions.assertThat(map.containsValue(true)).isFalse();

        Assertions.assertThat(map.computeBooleanTypedAtomic("absent-null", (key, old) -> null)).isNull();
        Assertions.assertThat(map.containsKey("absent-null")).isFalse();
        Assertions.assertThat(map.computeBooleanTypedAtomic("computed-false", (key, old) -> Boolean.FALSE))
                .isEqualTo(Boolean.FALSE);
        Assertions.assertThat(map.containsKey("computed-false")).isTrue();
        Assertions.assertThat(map.computeBooleanIfPresentTypedAtomic("computed-false", (key, old) -> null))
                .isNull();
        Assertions.assertThat(map.containsKey("computed-false")).isFalse();
        Assertions.assertThat(map.computeBooleanIfPresentTypedAtomic("missing", (key, old) -> {
            throw new AssertionError("absent callback must not run");
        })).isNull();

        Assertions.assertThat(map.mergeBooleanTypedAtomic("absent-false", false, (old, value) -> null))
                .isEqualTo(Boolean.FALSE);
        Assertions.assertThat(map.containsKey("absent-false")).isTrue();
        Assertions.assertThat(map.mergeBooleanTypedAtomic("absent-false", true, (old, value) -> null)).isNull();
        Assertions.assertThat(map.containsKey("absent-false")).isFalse();
        Assertions.assertThat(map.merge("absent-true", true, (old, value) -> null)).isTrue();
        Assertions.assertThat(map.getBoolean("absent-true")).isTrue();
        Assertions.assertThat(map.merge("absent-true", false, (old, value) -> old && value)).isFalse();
        Assertions.assertThat(map.containsKey("absent-true")).isTrue();
        Assertions.assertThat(map.merge("absent-true", true, (old, value) -> null)).isFalse();
        Assertions.assertThat(map.containsKey("absent-true")).isFalse();
        Assertions.assertThat(map.computeBooleanIfAbsent("predicate-false", key -> false)).isFalse();
        Assertions.assertThat(map.containsKey("predicate-false")).isTrue();
        Assertions.assertThat(map.getBoolean("predicate-false")).isFalse();

        map.put("jdk", Boolean.TRUE);
        Assertions.assertThat(map.computeIfPresentJDKAtomic("jdk", (key, old) -> Boolean.FALSE))
                .isEqualTo(Boolean.FALSE);
        Assertions.assertThat(map.containsKey("jdk")).isTrue();
        Assertions.assertThat(map.computeIfPresentJDKAtomic("jdk", (key, old) -> null)).isNull();
        Assertions.assertThat(map.containsKey("jdk")).isFalse();
        Assertions.assertThat(map.computeJDKAtomic("fresh-false", (key, old) -> Boolean.FALSE))
                .isEqualTo(Boolean.FALSE);
        Assertions.assertThat(map.containsKey("fresh-false")).isTrue();
        Assertions.assertThat(map.mergeJDKAtomic("jdk", Boolean.FALSE, (old, value) -> null))
                .isEqualTo(Boolean.FALSE);
        Assertions.assertThat(map.containsKey("jdk")).isTrue();
        Assertions.assertThat(map.mergeJDKAtomic("jdk", Boolean.TRUE, (old, value) -> null)).isNull();
        Assertions.assertThat(map.containsKey("jdk")).isFalse();
        Assertions.assertThat(map.size()).isEqualTo(map.sizeForced());
    }

    @Test
    public void atomicTypedMutatorsRetryWhenConcurrentWriteChangesObservedValue() throws Exception {
        final ConcurrentObject2IntMap<String> intMap = new ConcurrentObject2IntMap<>();
        intMap.put("k", 1);
        final CountDownLatch intEntered = new CountDownLatch(1);
        final CountDownLatch intRelease = new CountDownLatch(1);
        final AtomicInteger intCalls = new AtomicInteger();
        final AtomicInteger intSecondObserved = new AtomicInteger(-1);
        final AtomicReference<Integer> intReturned = new AtomicReference<>();
        final AtomicReference<Throwable> intFailure = new AtomicReference<>();
        final Thread intThread = new Thread(() -> {
            try {
                intReturned.set(intMap.computeIntTypedAtomic("k", (key, old) -> {
                    final int call = intCalls.getAndIncrement();
                    if (call == 0) {
                        intEntered.countDown();
                        try {
                            Assertions.checkTrue(intRelease.await(10L, TimeUnit.SECONDS),
                                    "int release latch timed out");
                        } catch (final InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                        return 100;
                    }
                    intSecondObserved.set(old);
                    return old + 1;
                }));
            } catch (final Throwable e) {
                intFailure.set(e);
            }
        }, "object2-int-atomic-retry");
        intThread.start();
        Assertions.checkTrue(intEntered.await(10_000, TimeUnit.MILLISECONDS),
                "int callback did not start");
        intMap.put("k", 5);
        intRelease.countDown();
        intThread.join(10_000);
        Assertions.assertThat(intThread.isAlive()).isFalse();
        Assertions.assertThat(intFailure.get()).isNull();
        Assertions.assertThat(intCalls.get()).isEqualTo(2);
        Assertions.assertThat(intSecondObserved.get()).isEqualTo(5);
        Assertions.assertThat(intReturned.get()).isEqualTo(Integer.valueOf(6));
        Assertions.assertThat(intMap.getInt("k")).isEqualTo(6);

        final ConcurrentObject2DoubleMap<String> doubleMap = new ConcurrentObject2DoubleMap<>();
        doubleMap.put("k", 1.5d);
        final CountDownLatch doubleEntered = new CountDownLatch(1);
        final CountDownLatch doubleRelease = new CountDownLatch(1);
        final AtomicInteger doubleCalls = new AtomicInteger();
        final AtomicReference<Double> doubleSecondObserved = new AtomicReference<>();
        final AtomicReference<Double> doubleReturned = new AtomicReference<>();
        final AtomicReference<Throwable> doubleFailure = new AtomicReference<>();
        final Thread doubleThread = new Thread(() -> {
            try {
                doubleReturned.set(doubleMap.computeDoubleTypedAtomic("k", (key, old) -> {
                    final int call = doubleCalls.getAndIncrement();
                    if (call == 0) {
                        doubleEntered.countDown();
                        try {
                            Assertions.checkTrue(doubleRelease.await(10L, TimeUnit.SECONDS),
                                    "double release latch timed out");
                        } catch (final InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                        return 100d;
                    }
                    doubleSecondObserved.set(old);
                    return old + 1d;
                }));
            } catch (final Throwable e) {
                doubleFailure.set(e);
            }
        }, "object2-double-atomic-retry");
        doubleThread.start();
        Assertions.checkTrue(doubleEntered.await(10_000, TimeUnit.MILLISECONDS),
                "double callback did not start");
        doubleMap.put("k", 5.5d);
        doubleRelease.countDown();
        doubleThread.join(10_000);
        Assertions.assertThat(doubleThread.isAlive()).isFalse();
        Assertions.assertThat(doubleFailure.get()).isNull();
        Assertions.assertThat(doubleCalls.get()).isEqualTo(2);
        Assertions.assertThat(doubleSecondObserved.get()).isEqualTo(Double.valueOf(5.5d));
        Assertions.assertThat(doubleReturned.get()).isEqualTo(Double.valueOf(6.5d));
        Assertions.assertThat(doubleMap.getDouble("k")).isEqualTo(6.5d);

        final ConcurrentObject2BooleanMap<String> booleanMap = new ConcurrentObject2BooleanMap<>();
        booleanMap.put("k", true);
        final CountDownLatch booleanEntered = new CountDownLatch(1);
        final CountDownLatch booleanRelease = new CountDownLatch(1);
        final AtomicInteger booleanCalls = new AtomicInteger();
        final AtomicReference<Boolean> booleanSecondObserved = new AtomicReference<>();
        final AtomicReference<Boolean> booleanReturned = new AtomicReference<>();
        final AtomicReference<Throwable> booleanFailure = new AtomicReference<>();
        final Thread booleanThread = new Thread(() -> {
            try {
                booleanReturned.set(booleanMap.computeBooleanTypedAtomic("k", (key, old) -> {
                    final int call = booleanCalls.getAndIncrement();
                    if (call == 0) {
                        booleanEntered.countDown();
                        try {
                            Assertions.checkTrue(booleanRelease.await(10L, TimeUnit.SECONDS),
                                    "boolean release latch timed out");
                        } catch (final InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                        return Boolean.FALSE;
                    }
                    booleanSecondObserved.set(old);
                    return Boolean.TRUE;
                }));
            } catch (final Throwable e) {
                booleanFailure.set(e);
            }
        }, "object2-boolean-atomic-retry");
        booleanThread.start();
        Assertions.checkTrue(booleanEntered.await(10_000, TimeUnit.MILLISECONDS),
                "boolean callback did not start");
        booleanMap.put("k", false);
        booleanRelease.countDown();
        booleanThread.join(10_000);
        Assertions.assertThat(booleanThread.isAlive()).isFalse();
        Assertions.assertThat(booleanFailure.get()).isNull();
        Assertions.assertThat(booleanCalls.get()).isEqualTo(2);
        Assertions.assertThat(booleanSecondObserved.get()).isEqualTo(Boolean.FALSE);
        Assertions.assertThat(booleanReturned.get()).isEqualTo(Boolean.TRUE);
        Assertions.assertThat(booleanMap.getBoolean("k")).isTrue();
    }

    @Test
    public void typedSnapshotEntriesExposePrimitivePayloadsAndGuardRemoval() {
        final ImmutableObject2IntEntry<String> intEntry = ImmutableObject2IntEntry.of("k", 3);
        Assertions.assertThat(intEntry.getKey()).isEqualTo("k");
        Assertions.assertThat(intEntry.getIntValue()).isEqualTo(3);
        Assertions.assertThat(intEntry).isEqualTo(ImmutableObject2IntEntry.of("k", 3));
        assertTypedSetValueRejected(() -> intEntry.setValue(4));

        final ImmutableObject2DoubleEntry<String> doubleEntry = ImmutableObject2DoubleEntry.of("k", Double.NaN);
        Assertions.assertThat(doubleEntry.getKey()).isEqualTo("k");
        Assertions.assertThat(Double.isNaN(doubleEntry.getDoubleValue())).isTrue();
        Assertions.assertThat(doubleEntry).isEqualTo(ImmutableObject2DoubleEntry.of("k", Double.NaN));
        assertTypedSetValueRejected(() -> doubleEntry.setValue(4d));

        final ImmutableObject2BooleanEntry<String> booleanEntry = ImmutableObject2BooleanEntry.of("k", false);
        Assertions.assertThat(booleanEntry.getKey()).isEqualTo("k");
        Assertions.assertThat(booleanEntry.getBooleanValue()).isFalse();
        Assertions.assertThat(booleanEntry).isEqualTo(ImmutableObject2BooleanEntry.of("k", false));
        assertTypedSetValueRejected(() -> booleanEntry.setValue(true));

        final NodeImmutableObject2IntEntry<String> intNode = NodeImmutableObject2IntEntry.of("one", 1);
        final NodeImmutableObject2IntEntry<String> intNext = NodeImmutableObject2IntEntry.of("two", 2);
        intNode.setNext(intNext);
        intNext.setPrev(intNode);
        Assertions.assertThat(intNode.getNext()).isSameAs(intNext);
        Assertions.assertThat(intNext.getPrev()).isSameAs(intNode);
        Assertions.assertThat(intNode.getIntValue()).isEqualTo(1);

        final NodeImmutableObject2DoubleEntry<String> doubleNode = NodeImmutableObject2DoubleEntry.of("one", 1.5d);
        final NodeImmutableObject2DoubleEntry<String> doubleNext = NodeImmutableObject2DoubleEntry.of("two", 2.5d);
        doubleNode.setNext(doubleNext);
        doubleNext.setPrev(doubleNode);
        Assertions.assertThat(doubleNode.getNext()).isSameAs(doubleNext);
        Assertions.assertThat(doubleNext.getPrev()).isSameAs(doubleNode);
        Assertions.assertThat(doubleNode.getDoubleValue()).isEqualTo(1.5d);

        final NodeImmutableObject2BooleanEntry<String> booleanNode = NodeImmutableObject2BooleanEntry.of("one", false);
        final NodeImmutableObject2BooleanEntry<String> booleanNext = NodeImmutableObject2BooleanEntry.of("two", true);
        booleanNode.setNext(booleanNext);
        booleanNext.setPrev(booleanNode);
        Assertions.assertThat(booleanNode.getNext()).isSameAs(booleanNext);
        Assertions.assertThat(booleanNext.getPrev()).isSameAs(booleanNode);
        Assertions.assertThat(booleanNode.getBooleanValue()).isFalse();

        final ConcurrentObject2IntMap<String> intMap = new ConcurrentObject2IntMap<>();
        intMap.put("one", 1);
        intMap.put("two", 2);
        final java.util.Iterator<it.unimi.dsi.fastutil.objects.Object2IntMap.Entry<String>> intIterator =
                intMap.object2IntEntrySet().iterator();
        Assertions.assertThat(intIterator.hasNext()).isTrue();
        final it.unimi.dsi.fastutil.objects.Object2IntMap.Entry<String> firstInt = intIterator.next();
        Assertions.assertThat(firstInt).isInstanceOf(NodeImmutableObject2IntEntry.class);
        Assertions.assertThat(firstInt.getIntValue()).isBetween(1, 2);
        assertTypedSetValueRejected(() -> firstInt.setValue(5));
        if ("one".equals(firstInt.getKey())) {
            intIterator.remove();
        }
        while (intIterator.hasNext()) {
            final it.unimi.dsi.fastutil.objects.Object2IntMap.Entry<String> current = intIterator.next();
            Assertions.assertThat(current.getIntValue()).isBetween(1, 2);
            if ("one".equals(current.getKey())) {
                intIterator.remove();
            }
        }
        Assertions.assertThat(intMap.size()).isEqualTo(1);

        final ConcurrentObject2DoubleMap<String> doubleMap = new ConcurrentObject2DoubleMap<>();
        doubleMap.put("one", Double.NaN);
        doubleMap.put("two", 2.5d);
        final java.util.Iterator<it.unimi.dsi.fastutil.objects.Object2DoubleMap.Entry<String>> doubleIterator =
                doubleMap.object2DoubleEntrySet().iterator();
        Assertions.assertThat(doubleIterator.hasNext()).isTrue();
        final it.unimi.dsi.fastutil.objects.Object2DoubleMap.Entry<String> firstDouble = doubleIterator.next();
        Assertions.assertThat(firstDouble).isInstanceOf(NodeImmutableObject2DoubleEntry.class);
        Assertions.assertThat(Double.isNaN(firstDouble.getDoubleValue()) || firstDouble.getDoubleValue() == 2.5d)
                .isTrue();
        assertTypedSetValueRejected(() -> firstDouble.setValue(5d));
        if ("one".equals(firstDouble.getKey())) {
            doubleIterator.remove();
        }
        while (doubleIterator.hasNext()) {
            final it.unimi.dsi.fastutil.objects.Object2DoubleMap.Entry<String> current = doubleIterator.next();
            if ("one".equals(current.getKey())) {
                Assertions.assertThat(Double.isNaN(current.getDoubleValue())).isTrue();
                doubleIterator.remove();
            } else {
                Assertions.assertThat(current.getDoubleValue()).isEqualTo(2.5d);
            }
        }
        Assertions.assertThat(doubleMap.size()).isEqualTo(1);

        final ConcurrentObject2BooleanMap<String> booleanMap = new ConcurrentObject2BooleanMap<>();
        booleanMap.put("one", false);
        booleanMap.put("two", true);
        final java.util.Iterator<it.unimi.dsi.fastutil.objects.Object2BooleanMap.Entry<String>> booleanIterator =
                booleanMap.object2BooleanEntrySet().iterator();
        Assertions.assertThat(booleanIterator.hasNext()).isTrue();
        final it.unimi.dsi.fastutil.objects.Object2BooleanMap.Entry<String> firstBoolean = booleanIterator.next();
        Assertions.assertThat(firstBoolean).isInstanceOf(NodeImmutableObject2BooleanEntry.class);
        assertTypedSetValueRejected(() -> firstBoolean.setValue(true));
        if ("one".equals(firstBoolean.getKey())) {
            booleanIterator.remove();
        }
        while (booleanIterator.hasNext()) {
            final it.unimi.dsi.fastutil.objects.Object2BooleanMap.Entry<String> current = booleanIterator.next();
            if ("one".equals(current.getKey())) {
                Assertions.assertThat(current.getBooleanValue()).isFalse();
                booleanIterator.remove();
            } else {
                Assertions.assertThat(current.getBooleanValue()).isTrue();
            }
        }
        Assertions.assertThat(booleanMap.size()).isEqualTo(1);
    }

    private static void assertTypedSetValueRejected(final Runnable mutation) {
        try {
            mutation.run();
            Assertions.fail("expected UnsupportedOperationException");
        } catch (final UnsupportedOperationException expected) {
            // expected
        }
    }

}
