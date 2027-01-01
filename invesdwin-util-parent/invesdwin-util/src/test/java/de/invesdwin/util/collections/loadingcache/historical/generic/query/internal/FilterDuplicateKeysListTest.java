package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.ImmutableGenericHistoricalEntry;
import de.invesdwin.util.time.date.FDateBuilder;

@NotThreadSafe
public class FilterDuplicateKeysListTest {

    private final List<IGenericHistoricalEntry<Integer>> expectedList = new ArrayList<IGenericHistoricalEntry<Integer>>() {
        {
            add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(0), 0));
            add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(1), 1));
            add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(2), 2));
        }
    };
    private final List<IGenericHistoricalEntry<Integer>> expectedListReverse = new ArrayList<IGenericHistoricalEntry<Integer>>() {
        {
            add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(2), 2));
            add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(1), 1));
            add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(0), 0));
        }
    };

    @Test
    public void testAdd() {
        final FilterDuplicateKeysList<Integer> list = new FilterDuplicateKeysList<Integer>(10);
        list.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(0), 0));
        list.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(0), 0));
        list.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(1), 1));
        list.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(2), 2));
        list.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(2), 2));
        Assertions.assertThat(list).hasSize(3);
        Assertions.assertThat(list).isEqualTo(expectedList);
    }

    @Test
    public void testAddReverse() {
        final FilterDuplicateKeysList<Integer> list = new FilterDuplicateKeysList<Integer>(10);
        list.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(2), 2));
        list.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(2), 2));
        list.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(1), 1));
        list.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(0), 0));
        list.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(0), 0));
        Assertions.assertThat(list).hasSize(3);
        Assertions.assertThat(list).isEqualTo(expectedListReverse);
    }

    @Test
    public void testAddAll() {
        final List<IGenericHistoricalEntry<Integer>> input = new ArrayList<IGenericHistoricalEntry<Integer>>();
        input.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(0), 0));
        input.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(0), 0));
        input.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(1), 1));
        input.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(2), 2));
        input.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(2), 2));
        final FilterDuplicateKeysList<Integer> list = new FilterDuplicateKeysList<Integer>(10);
        //can not use addAll in that direction, also not needed right now
        list.addAll(input);
        Assertions.assertThat(list).hasSize(3);
        Assertions.assertThat(list).isEqualTo(expectedList);
    }

    @Test
    public void testAddAllReverse() {
        final List<IGenericHistoricalEntry<Integer>> input = new ArrayList<IGenericHistoricalEntry<Integer>>();
        input.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(2), 2));
        input.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(2), 2));
        input.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(1), 1));
        input.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(0), 0));
        input.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(0), 0));
        final FilterDuplicateKeysList<Integer> list = new FilterDuplicateKeysList<Integer>(10);
        list.addAll(input);
        Assertions.assertThat(list).hasSize(3);
        Assertions.assertThat(list).isEqualTo(expectedListReverse);
    }

    @Test
    public void testAddAllReverseAfterAddFirst() {
        final List<IGenericHistoricalEntry<Integer>> input = new ArrayList<IGenericHistoricalEntry<Integer>>();
        input.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(2), 2));
        input.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(2), 2));
        input.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(1), 1));
        input.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(0), 0));
        input.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(0), 0));
        final FilterDuplicateKeysList<Integer> list = new FilterDuplicateKeysList<Integer>(10);
        list.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(2), 2));
        list.addAll(input);
        Assertions.assertThat(list).hasSize(3);
        Assertions.assertThat(list).isEqualTo(expectedListReverse);
    }

    @Test
    public void testAddAllReverseAfterAddLast() {
        final List<IGenericHistoricalEntry<Integer>> input = new ArrayList<IGenericHistoricalEntry<Integer>>();
        input.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(2), 2));
        input.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(2), 2));
        input.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(1), 1));
        input.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(0), 0));
        input.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(0), 0));
        final FilterDuplicateKeysList<Integer> list = new FilterDuplicateKeysList<Integer>(10);
        list.add(ImmutableGenericHistoricalEntry.of(FDateBuilder.newDate(0), 0));
        list.addAll(0, input);
        Assertions.assertThat(list).hasSize(3);
        Assertions.assertThat(list).isEqualTo(expectedListReverse);
    }

}
