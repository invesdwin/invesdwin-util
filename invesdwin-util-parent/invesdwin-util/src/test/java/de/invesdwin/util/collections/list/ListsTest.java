package de.invesdwin.util.collections.list;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.Arrays;

@NotThreadSafe
public class ListsTest {

    @Test
    public void testPackages() {
        final List<Integer> integers = new ArrayList<Integer>();
        for (int i = 0; i < 80; i++) {
            integers.add(i);
        }
        final List<? extends List<Integer>> packages = Lists.splitIntoPackageCount(integers, 8);
        Assertions.assertThat(packages).hasSize(8);
        for (final List<Integer> p : packages) {
            Assertions.assertThat(p).hasSize(10);
        }
    }

    @Test
    public void testRemoveRange() {
        final List<Integer> integers = new ArrayList<Integer>();
        for (int i = 0; i < 80; i++) {
            integers.add(i);
        }
        Assertions.checkEquals(Lists.removeRange(integers, 0, 0), 0);
        Assertions.checkEquals(80, integers.size());
        Assertions.checkEquals(Lists.removeRange(integers, 10, 20), 10);
        Assertions.checkEquals(70, integers.size());
    }

    @Test
    public void toListWithMapperPreservesOrderAndNulls() {
        final List<Integer> source = new ArrayList<Integer>();
        source.add(1);
        source.add(null);
        source.add(3);
        final List<String> mapped = Lists.toList(source, value -> value == null ? null : String.valueOf(value));
        Assertions.assertThat(mapped).isEqualTo(Arrays.asList("1", null, "3"));
        Assertions.assertThat(Lists.toList(source, value -> value)).isEqualTo(source);
    }

}
