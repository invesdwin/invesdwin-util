package de.invesdwin.util.collections.primitive.objkey;

import java.util.AbstractMap;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;

@NotThreadSafe
public class ConcurrentObject2ObjectMapTest {

    @Test
    public void configlessConstructorBuildsMutableStripedMap() {
        final ConcurrentObject2ObjectMap<String, Integer> map = new ConcurrentObject2ObjectMap<>(4, 32, 0.75f);
        map.put("a", Integer.valueOf(1));
        map.put("b", Integer.valueOf(2));
        Assertions.assertThat(map).hasSize(2);
        Assertions.assertThat(map.get("a")).isEqualTo(1);

        Assertions.assertThat(map.keySet().remove("a")).isTrue();
        Assertions.assertThat(map.containsKey("a")).isFalse();
        Assertions.assertThat(map).hasSize(1);

        Assertions.assertThat(map.entrySet()
                .remove(new AbstractMap.SimpleImmutableEntry<>("b", Integer.valueOf(2)))).isTrue();
        Assertions.assertThat(map).isEmpty();

        map.put("c", Integer.valueOf(3));
        map.put("d", Integer.valueOf(3));
        Assertions.assertThat(map.values().remove(Integer.valueOf(3))).isTrue();
        Assertions.assertThat(map).hasSize(1);
        Assertions.assertThat(map.values().remove(Integer.valueOf(3))).isTrue();
        Assertions.assertThat(map).isEmpty();
        Assertions.assertThat(map.keySet().remove("missing")).isFalse();
    }

}
