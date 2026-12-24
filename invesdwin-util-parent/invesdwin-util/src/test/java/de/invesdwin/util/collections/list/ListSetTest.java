package de.invesdwin.util.collections.list;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.Arrays;

@NotThreadSafe
public class ListSetTest {

    @Test
    public void testRemoveRangePreservesSetAndOrder() {
        final ListSet<Integer> set = new ListSet<Integer>();
        for (int i = 0; i < 6; i++) {
            set.add(i);
        }
        Assertions.assertThat(set.removeRange(0, 0)).isEqualTo(0);
        Assertions.assertThat(set).isEqualTo(Arrays.asList(0, 1, 2, 3, 4, 5));
        Assertions.assertThat(set.removeRange(2, 5)).isEqualTo(3);
        Assertions.assertThat(set).isEqualTo(Arrays.asList(0, 1, 5));
        Assertions.assertThat(set).hasSize(3);
        Assertions.assertThat(set.contains(2)).isFalse();
        Assertions.assertThat(set.contains(3)).isFalse();
        Assertions.assertThat(set.contains(5)).isTrue();
        Assertions.assertThat(set.addAll(Arrays.asList(2, 3))).isTrue();
        Assertions.assertThat(set).isEqualTo(Arrays.asList(0, 1, 5, 2, 3));
        Assertions.assertThat(set.contains(2)).isTrue();
    }

    @Test
    public void testRemoveRangeEmptySet() {
        final ListSet<Integer> set = new ListSet<Integer>();
        Assertions.assertThat(set.removeRange(0, 0)).isEqualTo(0);
        Assertions.assertThat(set).isEmpty();
    }

}
