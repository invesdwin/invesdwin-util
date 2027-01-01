package de.invesdwin.util.collections.loadingcache.map;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;

@NotThreadSafe
public class ConcurrentObject2ObjectMapLoadingCacheTest {

    @Test
    public void usesStripedObject2ObjectMapBackingAndKeepsNullLoadsAbsent() {
        final AtomicInteger loads = new AtomicInteger();
        final InspectableLoadingCache<FDateKey> cache = new InspectableLoadingCache<>(key -> {
            loads.incrementAndGet();
            return null;
        });
        Assertions.assertThat(cache.getBackingMap()).isInstanceOf(ConcurrentObject2ObjectMap.class);
        Assertions.assertThat(cache.get(new FDateKey("missing"))).isNull();
        Assertions.assertThat(loads.get()).isEqualTo(1);
        Assertions.assertThat(cache.containsKey(new FDateKey("missing"))).isFalse();
        Assertions.assertThat(cache.size()).isEqualTo(0);
    }

    @Test
    public void cachesPresentLoadWithoutReinvokingMapping() {
        final AtomicInteger loads = new AtomicInteger();
        final InspectableLoadingCache<FDateKey> cache = new InspectableLoadingCache<>(key -> {
            loads.incrementAndGet();
            return key.value;
        });
        final FDateKey key = new FDateKey("present");
        Assertions.assertThat(cache.get(key)).isEqualTo("present");
        Assertions.assertThat(cache.get(key)).isEqualTo("present");
        Assertions.assertThat(cache.getIfPresent(key)).isEqualTo("present");
        Assertions.assertThat(loads.get()).isEqualTo(1);
        Assertions.assertThat(cache.size()).isEqualTo(1);
    }

    private static final class InspectableLoadingCache<K> extends ConcurrentObject2ObjectMapLoadingCache<K, String> {

        InspectableLoadingCache(final Function<K, String> loadValue) {
            super(loadValue);
        }

        Object2ObjectMap<K, String> getBackingMap() {
            return (Object2ObjectMap<K, String>) map;
        }

    }

    private static final class FDateKey {

        private final String value;

        FDateKey(final String value) {
            this.value = value;
        }

        @Override
        public int hashCode() {
            return value.hashCode();
        }

        @Override
        public boolean equals(final Object obj) {
            return obj instanceof FDateKey && ((FDateKey) obj).value.equals(value);
        }

    }

}
