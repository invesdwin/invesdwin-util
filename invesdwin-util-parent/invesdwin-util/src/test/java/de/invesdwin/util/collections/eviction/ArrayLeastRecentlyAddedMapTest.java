package de.invesdwin.util.collections.eviction;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;

@NotThreadSafe
public class ArrayLeastRecentlyAddedMapTest {

    @Test
    public void softEvictionRemovesOldestKeysInGroups() {
        final ArrayLeastRecentlyAddedMap<String, Integer> map = new ArrayLeastRecentlyAddedMap<>(3);
        for (int i = 1; i <= 6; i++) {
            map.put(String.valueOf(i), Integer.valueOf(i));
        }
        Assertions.assertThat(map).hasSize(6);
        map.put("7", Integer.valueOf(7));
        Assertions.assertThat(map).hasSize(3);
        Assertions.assertThat(map.containsKey("1")).isFalse();
        Assertions.assertThat(map.containsKey("2")).isFalse();
        Assertions.assertThat(map.containsKey("3")).isFalse();
        Assertions.assertThat(map.containsKey("4")).isFalse();
        Assertions.assertThat(map.containsKey("5")).isTrue();
        Assertions.assertThat(map.containsKey("6")).isTrue();
        Assertions.assertThat(map.containsKey("7")).isTrue();
    }

    @Test
    public void removeAndClearResetOrderedState() {
        final ArrayLeastRecentlyAddedMap<String, Integer> map = new ArrayLeastRecentlyAddedMap<>(3);
        for (int i = 1; i <= 4; i++) {
            map.put(String.valueOf(i), Integer.valueOf(i));
        }
        Assertions.assertThat(map).hasSize(4);
        Assertions.assertThat(map.remove("1")).isEqualTo(1);
        Assertions.assertThat(map.containsKey("1")).isFalse();
        Assertions.assertThat(map.containsKey("2")).isTrue();
        map.clear();
        Assertions.assertThat(map).isEmpty();
        map.put("a", Integer.valueOf(1));
        map.put("b", Integer.valueOf(2));
        Assertions.assertThat(map.get("a")).isEqualTo(1);
        Assertions.assertThat(map.get("b")).isEqualTo(2);
    }

}
