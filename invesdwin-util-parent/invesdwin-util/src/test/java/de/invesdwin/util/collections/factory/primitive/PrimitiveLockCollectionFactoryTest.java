package de.invesdwin.util.collections.factory.primitive;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Lock;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.eviction.ConcurrentArrayLeastRecentlyAddedMap;
import de.invesdwin.util.collections.factory.HighConcurrencyLockCollectionFactory;
import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.collections.factory.SynchronizedLockCollectionFactory;
import de.invesdwin.util.collections.primitive.PrimitiveConcurrentMapConfig;
import de.invesdwin.util.collections.primitive.intkey.ConcurrentInt2FloatMap;
import de.invesdwin.util.collections.primitive.intkey.ConcurrentInt2IntMap;
import de.invesdwin.util.collections.primitive.intkey.ConcurrentInt2LongMap;
import de.invesdwin.util.collections.primitive.intkey.ConcurrentInt2ObjectMap;
import de.invesdwin.util.collections.primitive.longkey.ConcurrentLong2FloatMap;
import de.invesdwin.util.collections.primitive.longkey.ConcurrentLong2IntMap;
import de.invesdwin.util.collections.primitive.longkey.ConcurrentLong2LongMap;
import de.invesdwin.util.collections.primitive.longkey.ConcurrentLong2ObjectMap;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2BooleanMap;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2DoubleMap;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2IntMap;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2LongMap;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2ObjectMap;
import de.invesdwin.util.concurrent.lock.strategy.DefaultLockingStrategy;
import de.invesdwin.util.concurrent.lock.strategy.ILockingStrategy;
import de.invesdwin.util.lang.reflection.Reflections;
import it.unimi.dsi.fastutil.ints.Int2FloatMap;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2FloatMap;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2BooleanMap;
import it.unimi.dsi.fastutil.objects.Object2DoubleMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;

@NotThreadSafe
public class PrimitiveLockCollectionFactoryTest {

    @Test
    public void selectsFactoryImplementationByThreadSafetyAndHighConcurrency() {
        Assertions.checkSame(DisabledPrimitiveLockCollectionFactory.INSTANCE,
                IPrimitiveLockCollectionFactory.getInstance(false, false));
        Assertions.checkSame(DisabledPrimitiveLockCollectionFactory.INSTANCE,
                IPrimitiveLockCollectionFactory.getInstance(false, true));
        Assertions.checkSame(SynchronizedPrimitiveLockCollectionFactory.INSTANCE,
                IPrimitiveLockCollectionFactory.getInstance(true, false));
        Assertions.checkSame(HighConcurrencyPrimitiveLockCollectionFactory.INSTANCE,
                IPrimitiveLockCollectionFactory.getInstance(true, true));

        Assertions.assertThat(DisabledPrimitiveLockCollectionFactory.INSTANCE.isThreadSafe()).isFalse();
        Assertions.assertThat(DisabledPrimitiveLockCollectionFactory.INSTANCE.isHighConcurrency()).isFalse();
        Assertions.assertThat(SynchronizedPrimitiveLockCollectionFactory.INSTANCE.isThreadSafe()).isTrue();
        Assertions.assertThat(SynchronizedPrimitiveLockCollectionFactory.INSTANCE.isHighConcurrency()).isFalse();
        Assertions.assertThat(HighConcurrencyPrimitiveLockCollectionFactory.INSTANCE.isThreadSafe()).isTrue();
        Assertions.assertThat(HighConcurrencyPrimitiveLockCollectionFactory.INSTANCE.isHighConcurrency()).isTrue();

        final ILockCollectionFactory disabled = ILockCollectionFactory.getInstance(false);
        Assertions.assertThat(disabled.isThreadSafe()).isFalse();
        Assertions.assertThat(disabled.isHighConcurrency()).isFalse();
        Assertions.checkSame(disabled, ILockCollectionFactory.getInstance(false, true));
        Assertions.checkSame(disabled, ILockCollectionFactory.getInstance(false, false));
        Assertions.checkSame(DisabledPrimitiveLockCollectionFactory.INSTANCE, disabled.primitive());
        Assertions.assertThat(disabled.primitive().getClass().getSimpleName())
                .isEqualTo("DisabledPrimitiveLockCollectionFactory");

        final ILockCollectionFactory high = ILockCollectionFactory.getInstance(true);
        Assertions.checkSame(high, ILockCollectionFactory.getInstance(true, true));
        Assertions.checkSame(HighConcurrencyLockCollectionFactory.INSTANCE, high);
        Assertions.assertThat(high.getClass().getSimpleName()).isEqualTo("HighConcurrencyLockCollectionFactory");
        Assertions.assertThat(high.isThreadSafe()).isTrue();
        Assertions.assertThat(high.isHighConcurrency()).isTrue();
        Assertions.checkSame(HighConcurrencyPrimitiveLockCollectionFactory.INSTANCE, high.primitive());

        final ILockCollectionFactory low = ILockCollectionFactory.getInstance(true, false);
        Assertions.checkSame(low, ILockCollectionFactory.getInstance(true, false));
        Assertions.checkSame(SynchronizedLockCollectionFactory.INSTANCE, low);
        Assertions.assertThat(low.getClass().getSimpleName()).isEqualTo("SynchronizedLockCollectionFactory");
        Assertions.assertThat(low.isThreadSafe()).isTrue();
        Assertions.assertThat(low.isHighConcurrency()).isFalse();
        Assertions.checkSame(SynchronizedPrimitiveLockCollectionFactory.INSTANCE, low.primitive());
        Assertions.assertThat(low.newMap().getClass().getSimpleName()).isEqualTo("SynchronizedObject2ObjectMap");
        Assertions.assertThat(high.newMap().getClass().getSimpleName()).isEqualTo("SynchronizedObject2ObjectMap");
        Assertions.assertThat(high.newMap().getClass()).isSameAs(low.newMap().getClass());
        Assertions.assertThat(high.newConcurrentMap().getClass()).isSameAs(low.newConcurrentMap().getClass());
        Assertions.assertThat(high.primitive().newBitSet(8).getClass().getSimpleName())
                .isEqualTo("SynchronizedPrimitiveBitSet");
        Assertions.assertThat(high.newFastIterableMap().getClass().getSimpleName())
                .isEqualTo("ConcurrentFastIterableDelegateMap");
        Assertions.assertThat(high.newFastIterableSet().getClass().getSimpleName())
                .isEqualTo("ConcurrentFastIterableDelegateSet");
        Assertions.assertThat(low.newFastIterableMap().getClass().getSimpleName())
                .isEqualTo("SynchronizedFastIterableDelegateMap");
        Assertions.assertThat(low.newFastIterableSet().getClass().getSimpleName())
                .isEqualTo("SynchronizedFastIterableDelegateSet");
        Assertions.assertThat(high.newFastIterableLinkedMap().getClass().getSimpleName())
                .isEqualTo("SynchronizedFastIterableDelegateMap");
        Assertions.assertThat(high.newFastIterableIdentitySet().getClass().getSimpleName())
                .isEqualTo("SynchronizedFastIterableDelegateSet");
    }

    @Test
    public void createsTypedMapsWithMatchingDefaultReturnValuesInEachMode() {
        final IPrimitiveLockCollectionFactory[] factories = { DisabledPrimitiveLockCollectionFactory.INSTANCE,
                SynchronizedPrimitiveLockCollectionFactory.INSTANCE,
                HighConcurrencyPrimitiveLockCollectionFactory.INSTANCE };
        for (final IPrimitiveLockCollectionFactory factory : factories) {
            final Int2FloatMap intFloat = factory.newInt2FloatMap(32, 0.75f, 4);
            checkDefaultValue(intFloat, 999, ConcurrentInt2FloatMap.DEFAULT_VALUE);
            intFloat.put(1, 2.5f);
            Assertions.assertThat(intFloat.get(1)).isEqualTo(2.5f);

            final Int2IntMap intInt = factory.newInt2IntMap(32, 0.75f, 4);
            checkDefaultValue(intInt, 999, ConcurrentInt2IntMap.DEFAULT_VALUE);
            intInt.put(1, 2);
            Assertions.assertThat(intInt.get(1)).isEqualTo(2);

            final Int2LongMap intLong = factory.newInt2LongMap(32, 0.75f, 4);
            checkDefaultValue(intLong, 999, ConcurrentInt2LongMap.DEFAULT_VALUE);
            intLong.put(1, 2L);
            Assertions.assertThat(intLong.get(1)).isEqualTo(2L);

            final Int2ObjectMap<String> intObject = factory.newInt2ObjectMap(32, 0.75f, 4);
            Assertions.assertThat(intObject.get(999)).isNull();
            intObject.put(1, "one");
            Assertions.assertThat(intObject.get(1)).isEqualTo("one");

            final Long2FloatMap longFloat = factory.newLong2FloatMap(32, 0.75f, 4);
            checkDefaultValue(longFloat, 999L, ConcurrentLong2FloatMap.DEFAULT_VALUE);
            longFloat.put(1L, 2.5f);
            Assertions.assertThat(longFloat.get(1L)).isEqualTo(2.5f);

            final Long2IntMap longInt = factory.newLong2IntMap(32, 0.75f, 4);
            checkDefaultValue(longInt, 999L, ConcurrentLong2IntMap.DEFAULT_VALUE);
            longInt.put(1L, 2);
            Assertions.assertThat(longInt.get(1L)).isEqualTo(2);

            final Long2LongMap longLong = factory.newLong2LongMap(32, 0.75f, 4);
            checkDefaultValue(longLong, 999L, ConcurrentLong2LongMap.DEFAULT_VALUE);
            longLong.put(1L, 2L);
            Assertions.assertThat(longLong.get(1L)).isEqualTo(2L);

            final Long2ObjectMap<String> longObject = factory.newLong2ObjectMap(32, 0.75f, 4);
            Assertions.assertThat(longObject.get(999L)).isNull();
            longObject.put(1L, "one");
            Assertions.assertThat(longObject.get(1L)).isEqualTo("one");

            final Object2ObjectMap<String, String> objectObject = factory.newObject2ObjectMap(32, 0.75f, 4);
            Assertions.assertThat(objectObject.get("missing")).isNull();
            objectObject.put("one", "value");
            Assertions.assertThat(objectObject.get("one")).isEqualTo("value");

            final Object2LongMap<String> objectLong = factory.newObject2LongMap(32, 0.75f, 4);
            checkDefaultValue(objectLong, "missing", ConcurrentObject2LongMap.DEFAULT_VALUE);
            objectLong.put("one", 2L);
            Assertions.assertThat(objectLong.getLong("one")).isEqualTo(2L);

            final Object2IntMap<String> objectInt = factory.newObject2IntMap(32, 0.75f, 4);
            checkDefaultValue(objectInt, "missing", ConcurrentObject2IntMap.DEFAULT_VALUE);
            objectInt.put("one", 2);
            Assertions.assertThat(objectInt.getInt("one")).isEqualTo(2);

            final Object2DoubleMap<String> objectDouble = factory.newObject2DoubleMap(32, 0.75f, 4);
            checkDefaultValue(objectDouble, "missing", ConcurrentObject2DoubleMap.DEFAULT_VALUE);
            objectDouble.put("one", 2.5d);
            Assertions.assertThat(objectDouble.getDouble("one")).isEqualTo(2.5d);

            final Object2BooleanMap<String> objectBoolean = factory.newObject2BooleanMap(32, 0.75f, 4);
            checkDefaultValue(objectBoolean, "missing", ConcurrentObject2BooleanMap.DEFAULT_VALUE);
            objectBoolean.put("one", true);
            Assertions.assertThat(objectBoolean.getBoolean("one")).isTrue();
        }
    }

    @Test
    public void factoryDelegationPreservesBackingImplementationClasses() {
        final IPrimitiveLockCollectionFactory nonThreadSafe = IPrimitiveLockCollectionFactory.getInstance(false, false);
        Assertions.assertThat(nonThreadSafe.newObject2ObjectMap(16, 0.75f, 4).getClass().getSimpleName())
                .isEqualTo("Object2ObjectOpenHashMap");
        Assertions.assertThat(nonThreadSafe.newInt2FloatMap(16, 0.75f, 4).getClass().getSimpleName())
                .isEqualTo("Int2FloatOpenHashMap");

        final IPrimitiveLockCollectionFactory synchronizedFactory = IPrimitiveLockCollectionFactory.getInstance(true, false);
        Assertions.assertThat(synchronizedFactory.newObject2ObjectMap(16, 0.75f, 4).getClass().getSimpleName())
                .isEqualTo("SynchronizedObject2ObjectMap");
        Assertions.assertThat(synchronizedFactory.newInt2LongMap(16, 0.75f, 4).getClass().getSimpleName())
                .isEqualTo("SynchronizedInt2LongMap");

        final IPrimitiveLockCollectionFactory striped = IPrimitiveLockCollectionFactory.getInstance(true, true);
        Assertions.assertThat(striped.newObject2ObjectMap(16, 0.75f, 4).getClass().getSimpleName())
                .isEqualTo("ConcurrentObject2ObjectMap");
        Assertions.assertThat(striped.newInt2LongMap(16, 0.75f, 4).getClass().getSimpleName())
                .isEqualTo("ConcurrentInt2LongMap");

        Assertions.assertThat(ILockCollectionFactory.getInstance(false).newMap().getClass().getSimpleName())
                .isEqualTo("Object2ObjectOpenHashMap");
        Assertions.assertThat(ILockCollectionFactory.getInstance(true).newMap().getClass().getSimpleName())
                .isEqualTo("SynchronizedObject2ObjectMap");
        Assertions.assertThat(IPrimitiveLockCollectionFactory.getConcurrencyLevelForInitialCapacity(256)).isEqualTo(16);
    }

    @Test
    public void stripedLruBackingKeepsAdaptedMapImplementation() {
        final ConcurrentArrayLeastRecentlyAddedMap<String, Integer> lru = new ConcurrentArrayLeastRecentlyAddedMap<>(128);
        Assertions.assertThat(lru.put("one", Integer.valueOf(1))).isNull();
        Assertions.assertThat(lru.get("one")).isEqualTo(1);
        Assertions.assertThat(lru.get("missing")).isNull();
    }

    @Test
    public void factoryConstructedConcurrentMapsUseBlockingLockingStrategy() {
        final IPrimitiveLockCollectionFactory striped = IPrimitiveLockCollectionFactory.getInstance(true, true);
        final Object[] maps = { striped.newInt2FloatMap(32, 0.75f, 4), striped.newInt2IntMap(32, 0.75f, 4),
                striped.newInt2LongMap(32, 0.75f, 4), striped.newInt2ObjectMap(32, 0.75f, 4),
                striped.newLong2FloatMap(32, 0.75f, 4), striped.newLong2IntMap(32, 0.75f, 4),
                striped.newLong2LongMap(32, 0.75f, 4), striped.newLong2ObjectMap(32, 0.75f, 4),
                striped.newObject2ObjectMap(32, 0.75f, 4), striped.newObject2LongMap(32, 0.75f, 4),
                striped.newObject2IntMap(32, 0.75f, 4), striped.newObject2DoubleMap(32, 0.75f, 4),
                striped.newObject2BooleanMap(32, 0.75f, 4) };
        Assertions.assertThat(maps.length).isEqualTo(13);
        for (final Object map : maps) {
            Assertions.checkSame(DefaultLockingStrategy.INSTANCE,
                    Reflections.getFieldValue(map, "lockingStrategy"));
        }
        final ConcurrentArrayLeastRecentlyAddedMap<String, Integer> lru = new ConcurrentArrayLeastRecentlyAddedMap<>(128);
        final Object lruBacking = Reflections.getFieldValue(lru, "map");
        Assertions.checkSame(DefaultLockingStrategy.INSTANCE,
                Reflections.getFieldValue(lruBacking, "lockingStrategy"));
    }

    @Test
    public void configuredConcurrentMapConstructorsPreserveLockingStrategy() {
        final boolean[] invoked = { false };
        final ILockingStrategy strategy = new ILockingStrategy() {
            @Override
            public void lock(final Lock lock) {
                invoked[0] = true;
                lock.lock();
            }

            @Override
            public void lockInterruptibly(final Lock lock) throws InterruptedException {
                invoked[0] = true;
                lock.lockInterruptibly();
            }

            @Override
            public boolean tryLock(final Lock lock) {
                invoked[0] = true;
                return lock.tryLock();
            }

            @Override
            public boolean tryLock(final Lock lock, final long time, final TimeUnit unit) throws InterruptedException {
                invoked[0] = true;
                return lock.tryLock(time, unit);
            }

            @Override
            public boolean isDisabled() {
                return false;
            }
        };
        final PrimitiveConcurrentMapConfig config = new PrimitiveConcurrentMapConfig();
        config.setConcurrencyLevel(2);
        config.setLockingStrategy(strategy);

        final ConcurrentInt2FloatMap intFloat = new ConcurrentInt2FloatMap(config, 1f);
        checkLockingStrategyInvoked(invoked, () -> intFloat.put(1, 2f));
        final ConcurrentInt2IntMap intInt = new ConcurrentInt2IntMap(config, 1);
        checkLockingStrategyInvoked(invoked, () -> intInt.put(1, 2));
        final ConcurrentInt2LongMap intLong = new ConcurrentInt2LongMap(config, 1L);
        checkLockingStrategyInvoked(invoked, () -> intLong.put(1, 2L));
        final ConcurrentInt2ObjectMap<String> intObject = new ConcurrentInt2ObjectMap<>(config, null);
        checkLockingStrategyInvoked(invoked, () -> intObject.put(1, "one"));
        final ConcurrentLong2FloatMap longFloat = new ConcurrentLong2FloatMap(config, 1f);
        checkLockingStrategyInvoked(invoked, () -> longFloat.put(1L, 2f));
        final ConcurrentLong2IntMap longInt = new ConcurrentLong2IntMap(config, 1);
        checkLockingStrategyInvoked(invoked, () -> longInt.put(1L, 2));
        final ConcurrentLong2LongMap longLong = new ConcurrentLong2LongMap(config, 1L);
        checkLockingStrategyInvoked(invoked, () -> longLong.put(1L, 2L));
        final ConcurrentLong2ObjectMap<String> longObject = new ConcurrentLong2ObjectMap<>(config, null);
        checkLockingStrategyInvoked(invoked, () -> longObject.put(1L, "one"));
        final ConcurrentObject2LongMap<String> objectLong = new ConcurrentObject2LongMap<>(config, 1L);
        checkLockingStrategyInvoked(invoked, () -> objectLong.put("one", 2L));
        final ConcurrentObject2IntMap<String> objectInt = new ConcurrentObject2IntMap<>(config, 1);
        checkLockingStrategyInvoked(invoked, () -> objectInt.put("one", 2));
        final ConcurrentObject2DoubleMap<String> objectDouble = new ConcurrentObject2DoubleMap<>(config, 1d);
        checkLockingStrategyInvoked(invoked, () -> objectDouble.put("one", 2d));
        final ConcurrentObject2BooleanMap<String> objectBoolean = new ConcurrentObject2BooleanMap<>(config, true);
        checkLockingStrategyInvoked(invoked, () -> objectBoolean.put("one", true));
        final ConcurrentObject2ObjectMap<String, Integer> objectObject =
                new ConcurrentObject2ObjectMap<>(config, null);
        checkLockingStrategyInvoked(invoked, () -> objectObject.put("one", 2));
    }

    private static void checkLockingStrategyInvoked(final boolean[] invoked, final Runnable operation) {
        invoked[0] = false;
        operation.run();
        Assertions.assertThat(invoked[0]).isTrue();
    }

    private static void checkDefaultValue(final Int2FloatMap map, final int key, final float expected) {
        Assertions.assertThat(map.get(key)).isEqualTo(expected);
    }

    private static void checkDefaultValue(final Int2IntMap map, final int key, final int expected) {
        Assertions.assertThat(map.get(key)).isEqualTo(expected);
    }

    private static void checkDefaultValue(final Int2LongMap map, final int key, final long expected) {
        Assertions.assertThat(map.get(key)).isEqualTo(expected);
    }

    private static void checkDefaultValue(final Long2FloatMap map, final long key, final float expected) {
        Assertions.assertThat(map.get(key)).isEqualTo(expected);
    }

    private static void checkDefaultValue(final Long2IntMap map, final long key, final int expected) {
        Assertions.assertThat(map.get(key)).isEqualTo(expected);
    }

    private static void checkDefaultValue(final Long2LongMap map, final long key, final long expected) {
        Assertions.assertThat(map.get(key)).isEqualTo(expected);
    }

    private static <K> void checkDefaultValue(final Object2LongMap<K> map, final K key, final long expected) {
        Assertions.assertThat(map.getLong(key)).isEqualTo(expected);
    }

    private static <K> void checkDefaultValue(final Object2IntMap<K> map, final K key, final int expected) {
        Assertions.assertThat(map.getInt(key)).isEqualTo(expected);
    }

    private static <K> void checkDefaultValue(final Object2DoubleMap<K> map, final K key, final double expected) {
        Assertions.assertThat(map.getDouble(key)).isEqualTo(expected);
    }

    private static <K> void checkDefaultValue(final Object2BooleanMap<K> map, final K key, final boolean expected) {
        Assertions.assertThat(map.getBoolean(key)).isEqualTo(expected);
    }

}
