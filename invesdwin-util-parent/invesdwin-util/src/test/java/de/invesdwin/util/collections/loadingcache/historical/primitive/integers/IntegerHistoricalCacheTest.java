package de.invesdwin.util.collections.loadingcache.historical.primitive.integers;

import de.invesdwin.util.collections.iterable.IIntegerIterator;
import de.invesdwin.util.collections.iterable.IIntegerIterable;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.iterable.IGenericIterator;
import de.invesdwin.util.collections.list.Lists;
import de.invesdwin.util.collections.loadingcache.historical.ADefaultQueryCoreHistoricalCacheTest;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.listener.IHistoricalCacheOnClearListener;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query.DisabledIntegerHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query.IIntegerHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query.IIntegerHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query.IIntegerHistoricalCacheQueryWithFuture;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryWithFuture;
import de.invesdwin.util.math.Integers;
import de.invesdwin.util.math.expression.lambda.IEvaluateIntegerFDate;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDateBuilder;
import de.invesdwin.util.time.date.IFDateProvider;

@NotThreadSafe
public class IntegerHistoricalCacheTest {

    private static final FDate DAY_ZERO = FDateBuilder.newDate(1990, 1, 1);
    private static final boolean[] PRESENT = { false, false, true, true, true, true };
    private static final int[] VALUES = { 0, 0, -7, 13, 2, -2 };
    private static final FDate[] DAYS = createDays();

    private static FDate[] createDays() {
        final FDate[] days = new FDate[PRESENT.length];
        for (int i = 0; i < days.length; i++) {
            days[i] = DAY_ZERO.addDays(i);
        }
        return days;
    }

    private static Integer loadNullable(final IFDateProvider key) {
        final FDate date = key.asFDate();
        for (int i = 0; i < DAYS.length; i++) {
            if (DAYS[i].equals(date)) {
                if (!PRESENT[i]) {
                    return null;
                }
                return Integer.valueOf(VALUES[i]);
            }
        }
        return null;
    }

    private static int loadPrimitive(final IFDateProvider key) {
        final FDate date = key.asFDate();
        for (int i = 0; i < DAYS.length; i++) {
            if (DAYS[i].equals(date)) {
                if (!PRESENT[i]) {
                    return Integers.DEFAULT_MISSING_VALUE;
                }
                return VALUES[i];
            }
        }
        return Integers.DEFAULT_MISSING_VALUE;
    }

    @Test
    public void scalarAndPresenceParityAcrossBackingModes() {
        final Object[][] modes = { { Integer.valueOf(0), true, false }, { Integer.valueOf(3), true, false },
                { null, true, false }, { Integer.valueOf(3), true, true }, { null, true, true },
                { Integer.valueOf(3), false, false } };
        for (final Object[] mode : modes) {
            final Integer maximumSize = (Integer) mode[0];
            final boolean threadSafe = (Boolean) mode[1];
            final boolean highConcurrency = (Boolean) mode[2];
            final String label = "max=" + maximumSize + ",threadSafe=" + threadSafe + ",high=" + highConcurrency;
            final GenericIntegerOracle generic = new GenericIntegerOracle(maximumSize, threadSafe, highConcurrency);
            final TypedIntegerCache typed = new TypedIntegerCache(maximumSize, threadSafe, highConcurrency);
            runParityScript(label, generic, typed);
            Assertions.assertThat(generic.loads.get()).as(label + " generic=" + generic.loads.get()
                    + " typed=" + typed.loads.get()).isGreaterThanOrEqualTo(typed.loads.get());
        }
    }

    private void runParityScript(final String label, final GenericIntegerOracle generic, final TypedIntegerCache typed) {
        final IGenericHistoricalCacheQuery<Integer> gq = generic.query();
        final IIntegerHistoricalCacheQuery tq = typed.query();
        assertScalar(label + " current zero", gq.getValue(DAYS[2]), tq.getValue(DAYS[2]));
        assertScalar(label + " current nan", gq.getValue(DAYS[3]), tq.getValue(DAYS[3]));
        assertScalar(label + " current null", gq.getValue(DAYS[0]), tq.getValue(DAYS[0]));
        assertScalar(label + " current neg", gq.getValue(DAYS[5]), tq.getValue(DAYS[5]));
        Assertions.assertThat(gq.getKey(DAYS[4])).as(label + " key").isEqualTo(tq.getKey(DAYS[4]));
        Assertions.assertThat(gq.getEntryIfPresent(DAYS[5]) == null)
                .as(label + " present entry unloaded")
                .isEqualTo(tq.getEntryIfPresent(DAYS[5]) == null);

        for (int shift = 0; shift <= 3; shift++) {
            final FDate queryKey = DAYS[5];
            assertScalar(label + " previous value " + shift, gq.getPreviousValue(queryKey, shift),
                    tq.getPreviousValue(queryKey, shift));
            assertEntry(label + " previous entry " + shift, gq.getPreviousEntry(queryKey, shift),
                    tq.getPreviousEntry(queryKey, shift));
            Assertions.assertThat(gq.getPreviousKey(queryKey, shift)).as(label + " previous key " + shift)
                    .isEqualTo(tq.getPreviousKey(queryKey, shift));
        }
        Assertions.assertThat(Lists.toListWithoutHasNext(gq.getPreviousKeys(DAYS[5], 4)))
                .as(label + " previous keys")
                .isEqualTo(Lists.toListWithoutHasNext(tq.getPreviousKeys(DAYS[5], 4)));
        assertEntryScalarList(label + " previous entries", gq.getPreviousEntries(DAYS[5], 4),
                tq.getPreviousEntries(DAYS[5], 4));
        assertScalarList(label + " previous scalar values", normalizeGenericScalars(gq.getPreviousValues(DAYS[5], 4)), typedScalars(tq.getPreviousValues(DAYS[5], 4)));

        final IGenericHistoricalCacheQueryWithFuture<Integer> gf = gq.setFutureEnabled();
        final IIntegerHistoricalCacheQueryWithFuture tf = tq.setFutureEnabled();
        for (int shift = 0; shift <= 2; shift++) {
            assertScalar(label + " next value " + shift, gf.getNextValue(DAYS[2], shift), tf.getNextValue(DAYS[2], shift));
            assertEntry(label + " next entry " + shift, gf.getNextEntry(DAYS[2], shift), tf.getNextEntry(DAYS[2], shift));
            Assertions.assertThat(gf.getNextKey(DAYS[2], shift)).as(label + " next key " + shift)
                    .isEqualTo(tf.getNextKey(DAYS[2], shift));
        }
        final IGenericIterable<FDate> genericNextKeys = gf.getNextKeys(DAYS[2], 3);
        final IGenericIterable<FDate> typedNextKeys = tf.getNextKeys(DAYS[2], 3);
        Assertions.assertThat(genericNextKeys == null).as(label + " generic next keys null")
                .isEqualTo(typedNextKeys == null);
        if (genericNextKeys != null && typedNextKeys != null) {
            Assertions.assertThat(Lists.toListWithoutHasNext(genericNextKeys))
                    .as(label + " next keys")
                    .isEqualTo(Lists.toListWithoutHasNext(typedNextKeys));
        }
        final IGenericIterable<IGenericHistoricalEntry<Integer>> genericNextEntries = gf.getNextEntries(DAYS[2], 3);
        final IGenericIterable<IIntegerEntry> typedNextEntries = tf.getNextEntries(DAYS[2], 3);
        Assertions.assertThat(genericNextEntries == null).as(label + " generic next entries null")
                .isEqualTo(typedNextEntries == null);
        assertEntryScalarList(label + " next entries", genericNextEntries, typedNextEntries);
        if (genericNextEntries != null && typedNextEntries != null) {
            assertScalarList(label + " next scalar values", normalizeGenericScalars(gf.getNextValues(DAYS[2], 3)),
                    typedScalars(tf.getNextValues(DAYS[2], 3)));
        }

        Assertions.assertThat(Lists.toListWithoutHasNext(gq.getKeys(DAYS[1], DAYS[4])))
                .as(label + " range keys")
                .isEqualTo(Lists.toListWithoutHasNext(tq.getKeys(DAYS[1], DAYS[4])));
        assertEntryScalarList(label + " range entries", gq.getEntries(DAYS[1], DAYS[4]),
                tq.getEntries(DAYS[1], DAYS[4]));
        assertScalarList(label + " range scalar values", normalizeGenericScalars(gq.getValues(DAYS[1], DAYS[4])),
                typedScalars(tq.getValues(DAYS[1], DAYS[4])));
        Assertions.assertThat(Lists.toListWithoutHasNext(gq.getKeysCached(DAYS[1], DAYS[4])))
                .as(label + " cached range keys")
                .isEqualTo(Lists.toListWithoutHasNext(tq.getKeysCached(DAYS[1], DAYS[4])));
        assertEntryScalarList(label + " cached range entries", gq.getEntriesCached(DAYS[1], DAYS[4]),
                tq.getEntriesCached(DAYS[1], DAYS[4]));
        assertScalarList(label + " cached range scalar values", normalizeGenericScalars(
                gq.getValuesCached(DAYS[1], DAYS[4])), typedScalars(tq.getValuesCached(DAYS[1], DAYS[4])));
        Assertions.assertThat(gq.size(DAYS[1], DAYS[4])).as(label + " size")
                .isEqualTo(tq.size(DAYS[1], DAYS[4]));
        Assertions.assertThat(gq.sizeCached(DAYS[1], DAYS[4])).as(label + " size cached")
                .isEqualTo(tq.sizeCached(DAYS[1], DAYS[4]));

        assertScalar(label + " same between", gq.getPreviousValueWithSameValueBetween(DAYS[0], DAYS[4], 13),
                tq.getPreviousValueWithSameValueBetween(DAYS[0], DAYS[4], 13));
        Assertions.assertThat(gq.getPreviousKeyWithSameValueBetween(DAYS[0], DAYS[4], 13))
                .as(label + " same key between")
                .isEqualTo(tq.getPreviousKeyWithSameValueBetween(DAYS[0], DAYS[4], 13));
        assertEntry(label + " same entry between", gq.getPreviousEntryWithSameValueBetween(DAYS[0], DAYS[4], 13),
                tq.getPreviousEntryWithSameValueBetween(DAYS[0], DAYS[4], 13));
        assertScalar(label + " diff between", gq.getPreviousValueWithDifferentValueBetween(DAYS[0], DAYS[4], 13),
                tq.getPreviousValueWithDifferentValueBetween(DAYS[0], DAYS[4], 13));
        assertScalar(label + " same max shift", gq.getPreviousValueWithSameValue(DAYS[5], 3, -2),
                tq.getPreviousValueWithSameValue(DAYS[5], 3, -2));
        assertEntry(label + " diff max shift", gq.getPreviousEntryWithDifferentValue(DAYS[5], 2, -2),
                tq.getPreviousEntryWithDifferentValue(DAYS[5], 2, -2));

        assertEntry(label + " compute entry", gq.computeEntry(DAYS[4]), tq.computeEntry(DAYS[4]));
        assertScalar(label + " compute value", gq.computeValue(DAYS[4]), tq.computeValue(DAYS[4]));
        Assertions.assertThat(gq.computeKey(DAYS[4])).as(label + " compute key").isEqualTo(tq.computeKey(DAYS[4]));

        assertFilteredParity(label, generic, typed);
        assertClampedBoundaryDuplicates(label, generic, typed);

        final boolean[] genericCleared = { false };
        final boolean[] typedCleared = { false };
        generic.registerOnClearListener(new IHistoricalCacheOnClearListener() {
            @Override
            public void onClear() {
                genericCleared[0] = true;
            }
        });
        typed.registerOnClearListener(new IHistoricalCacheOnClearListener() {
            @Override
            public void onClear() {
                typedCleared[0] = true;
            }
        });
        generic.clear();
        typed.clear();
        Assertions.assertThat(typedCleared[0]).as(label + " clear listener").isEqualTo(genericCleared[0]);
        Assertions.assertThat(generic.size()).as(label + " cleared generic").isEqualTo(typed.size());
    }

    private void assertFilteredParity(final String label, final GenericIntegerOracle generic,
            final TypedIntegerCache typed) {
        final IGenericHistoricalCacheQueryElementFilter<Integer> genericFilter = (valueKey, value) -> value != null
                && value.intValue() >= 2;
        final IIntegerHistoricalCacheQueryElementFilter typedFilter =
                (valueKey, entry) -> entry.isValuePresent() && entry.getValue() >= 2;
        assertScalar(label + " filtered future", generic.query().setFutureEnabled().setElementFilter(genericFilter)
                .getNextValue(DAYS[2], 2), typed.query().setFutureEnabled().setElementFilter(typedFilter)
                        .getNextValue(DAYS[2], 2));
        final IGenericHistoricalCacheQuery<Integer> genericFilteredPrev = generic.query().setElementFilter(genericFilter);
        final IIntegerHistoricalCacheQuery typedFilteredPrev = typed.query().setElementFilter(typedFilter);
        assertScalar(label + " filtered previous", genericFilteredPrev.getPreviousValue(DAYS[5], 2),
                typedFilteredPrev.getPreviousValue(DAYS[5], 2));
        assertScalar(label + " filtered previous null", genericFilteredPrev.getPreviousValue(DAYS[2], 2),
                typedFilteredPrev.getPreviousValue(DAYS[2], 2));
    }

    private void assertClampedBoundaryDuplicates(final String label, final GenericIntegerOracle generic,
            final TypedIntegerCache typed) {
        final IGenericHistoricalCacheQuery<Integer> genericQuery = generic.query();
        final IIntegerHistoricalCacheQuery typedQuery = typed.query();
        assertEntryScalarList(label + " clamped previous entries", genericQuery.getPreviousEntries(DAYS[1], 4),
                typedQuery.getPreviousEntries(DAYS[1], 4));
        final List<Integer> genericPrevious = normalizeGenericScalars(genericQuery.getPreviousValues(DAYS[1], 4));
        final List<Integer> typedPrevious = typedScalars(typedQuery.getPreviousValues(DAYS[1], 4));
        Assertions.assertThat(genericPrevious.size()).as(label + " generic clamped previous size").isEqualTo(0);
        Assertions.assertThat(typedPrevious.size()).as(label + " typed clamped previous size").isEqualTo(0);
        assertScalarList(label + " clamped previous values", genericPrevious, typedPrevious);
        assertEntryScalarList(label + " present clamped previous entries", genericQuery.getPreviousEntries(DAYS[2], 4),
                typedQuery.getPreviousEntries(DAYS[2], 4));
        final List<Integer> genericPresentPrevious = normalizeGenericScalars(genericQuery.getPreviousValues(DAYS[2], 4));
        final List<Integer> typedPresentPrevious = typedScalars(typedQuery.getPreviousValues(DAYS[2], 4));
        assertScalarList(label + " present clamped previous values", genericPresentPrevious, typedPresentPrevious);
        final IGenericHistoricalCacheQueryWithFuture<Integer> genericFuture = genericQuery.setFutureEnabled();
        final IIntegerHistoricalCacheQueryWithFuture typedFuture = typedQuery.setFutureEnabled();
        assertEntryScalarList(label + " clamped next entries", genericFuture.getNextEntries(DAYS[5], 4),
                typedFuture.getNextEntries(DAYS[5], 4));
        Assertions.assertThat(Lists.toListWithoutHasNext(genericFuture.getNextValues(DAYS[5], 4))).as(label + " generic clamped next size")
                .hasSize(1);
        final List<Integer> genericNext = normalizeGenericScalars(genericFuture.getNextValues(DAYS[5], 4));
        final List<Integer> typedNext = typedScalars(typedFuture.getNextValues(DAYS[5], 4));
        Assertions.assertThat(typedNext.size()).as(label + " typed clamped next size").isEqualTo(1);
        assertScalarList(label + " clamped next values", genericNext, typedNext);
    }

    private static void assertEntry(final String label, final IGenericHistoricalEntry<Integer> genericEntry,
            final IIntegerEntry typedEntry) {
        assertEntryScalar(label, genericEntry, typedEntry);
        final boolean expectedPresent = genericEntry != null && genericEntry.getValue() != null;
        if (typedEntry != null) {
            Assertions.assertThat(typedEntry.isLoaded()).as(label + " typed loaded").isTrue();
            Assertions.assertThat(typedEntry.isValuePresent()).as(label + " typed presence")
                    .isEqualTo(expectedPresent);
            if (expectedPresent) {
                Assertions.assertThat(genericEntry.getKey()).as(label + " entry key")
                        .isEqualTo(typedEntry.getKey());
            }
        } else {
            Assertions.assertThat(expectedPresent).as(label + " missing entry").isFalse();
        }
    }

    private static void assertEntryScalar(final String label, final IGenericHistoricalEntry<Integer> genericEntry,
            final IIntegerEntry typedEntry) {
        final Integer genericValue = genericEntry == null ? null : genericEntry.getValue();
        final int typedValue = typedEntry == null || !typedEntry.isValuePresent() ? Integers.DEFAULT_MISSING_VALUE
                : typedEntry.getValue();
        assertScalar(label, genericValue, typedValue);
    }

    private static void assertScalar(final String label, final Integer genericValue, final int typedValue) {
        final int normalized = Integers.nullToZero(genericValue);
        Assertions.assertThat(normalized == typedValue).as(label + " generic=" + normalized
                + " typed=" + typedValue).isTrue();
    }

    private static void assertEntryScalarList(final String label,
            final IGenericIterable<IGenericHistoricalEntry<Integer>> genericEntries,
            final IGenericIterable<IIntegerEntry> typedEntries) {
        final List<Integer> genericScalars = normalizeGenericEntries(genericEntries);
        final List<Integer> typedScalars = typedEntryScalars(typedEntries);
        assertScalarList(label, genericScalars, typedScalars);
    }

    private static List<Integer> normalizeGenericEntries(
            final IGenericIterable<IGenericHistoricalEntry<Integer>> entries) {
        final List<Integer> scalars = new ArrayList<>();
        if (entries == null) {
            return scalars;
        }
        try (IGenericIterator<IGenericHistoricalEntry<Integer>> iterator = entries.iterator()) {
            while (iterator.hasNext()) {
                final IGenericHistoricalEntry<Integer> entry = iterator.next();
                final Integer value = entry == null || entry.getValue() == null ? null : entry.getValue();
                scalars.add(Integers.nullToZero(value));
            }
        }
        return scalars;
    }

    private static List<Integer> normalizeGenericScalars(final IGenericIterable<Integer> values) {
        final List<Integer> scalars = new ArrayList<>();
        try (IGenericIterator<Integer> iterator = values.iterator()) {
            while (iterator.hasNext()) {
                scalars.add(Integers.nullToZero(iterator.next()));
            }
        }
        return scalars;
    }

    private static List<Integer> typedEntryScalars(final IGenericIterable<IIntegerEntry> entries) {
        final List<Integer> scalars = new ArrayList<>();
        if (entries == null) {
            return scalars;
        }
        try (IGenericIterator<IIntegerEntry> iterator = entries.iterator()) {
            while (iterator.hasNext()) {
                final IIntegerEntry entry = iterator.next();
                scalars.add(Integer.valueOf(entry == null || !entry.isValuePresent() ? Integers.DEFAULT_MISSING_VALUE
                        : entry.getValue()));
            }
        }
        return scalars;
    }

    private static List<Integer> typedScalars(final IIntegerIterable values) {
        final List<Integer> scalars = new ArrayList<>();
        try (IIntegerIterator iterator = values.iterator()) {
            while (iterator.hasNext()) {
                scalars.add(Integer.valueOf(iterator.next()));
            }
        }
        return scalars;
    }

    private static void assertScalarList(final String label, final List<Integer> expected, final List<Integer> actual) {
        Assertions.assertThat(actual.size()).as(label + " scalar list size").isEqualTo(expected.size());
        for (int i = 0; i < expected.size(); i++) {
            Assertions.assertThat(expected.get(i).intValue() == actual.get(i).intValue())
                    .as(label + " scalar list index " + i).isTrue();
        }
    }

    @Test
    public void typedEntriesDerivePresenceFromMissingSentinel() {
        final FDate key = DAY_ZERO;
        final ImmutableIntegerHistoricalEntry zero = ImmutableIntegerHistoricalEntry.of(key, 0);
        Assertions.assertThat(zero.isLoaded()).isTrue();
        Assertions.assertThat(zero.isValuePresent()).isFalse();
        Assertions.assertThat(zero.getValue()).isEqualTo(0);
        final ImmutableIntegerHistoricalEntry negative = ImmutableIntegerHistoricalEntry.of(key, -7);
        Assertions.assertThat(negative.getValue()).isEqualTo(-7);
        Assertions.assertThat(negative.equals(zero)).isFalse();
        final ImmutableIntegerHistoricalEntry loadedMissing = ImmutableIntegerHistoricalEntry.ofMissing(key);
        Assertions.assertThat(loadedMissing.isLoaded()).isTrue();
        Assertions.assertThat(loadedMissing.isValuePresent()).isFalse();
        Assertions.assertThat(loadedMissing.getValue()).isEqualTo(Integers.DEFAULT_MISSING_VALUE);
        Assertions.assertThat(loadedMissing.asBoxedEntry().getValue()).isNull();
        Assertions.assertThat(zero.asBoxedEntry().getValue()).isNull();

        final IIntegerHistoricalCacheQueryElementFilter disabled = DisabledIntegerHistoricalCacheQueryElementFilter
                .getInstance();
        Assertions.assertThat(disabled.isValid(key, loadedMissing)).isTrue();
        final ImmutableIntegerHistoricalEntry ghost = ImmutableIntegerHistoricalEntry.ofMissing(key);
        Assertions.assertThat(ghost.isValuePresent()).isFalse();

        final TypedIntegerCache typed = new TypedIntegerCache(null, true, false);
        final IIntegerHistoricalCacheQuery query = typed.query();
        final IIntegerEntry typedNull = query.getEntry(DAYS[0]);
        Assertions.assertThat(typedNull).isNull();
        Assertions.assertThat(typed.getEntryIfPresentUnadjusted(DAYS[0])).isNotNull();
        Assertions.assertThat(typed.containsKey(DAYS[0])).isTrue();
        Assertions.assertThat(typed.size()).isEqualTo(1);
        final IIntegerEntry typedZero = query.getEntry(DAYS[1]);
        Assertions.assertThat(typedZero).isNull();
        final IIntegerEntry typedNegative = query.getEntry(DAYS[2]);
        Assertions.assertThat(typedNegative.isValuePresent()).isTrue();
        Assertions.assertThat(typedNegative.getValue()).isEqualTo(-7);
        Assertions.assertThat(query.getValue(DAYS[2])).isEqualTo(-7);

        final IndexedIntegerHistoricalEntry lazy = new IndexedIntegerHistoricalEntry(typed.internalMethods(), DAYS[4]);
        Assertions.assertThat(lazy.isLoaded()).isFalse();
        Assertions.assertThat(lazy.isValuePresent()).isFalse();
        Assertions.assertThat(lazy.getValueIfPresent()).isEqualTo(Integers.DEFAULT_MISSING_VALUE);
        lazy.setValue(typed.internalMethods(), DAYS[4], 0);
        Assertions.assertThat(lazy.isLoaded()).isTrue();
        Assertions.assertThat(lazy.isValuePresent()).isFalse();
        Assertions.assertThat(lazy.getValue()).isEqualTo(0);
        lazy.setValue(typed.internalMethods(), DAYS[4], -7);
        Assertions.assertThat(lazy.getValue()).isEqualTo(-7);
        lazy.setLoadedMissing(typed.internalMethods(), DAYS[4]);
        Assertions.assertThat(lazy.isLoaded()).isTrue();
        Assertions.assertThat(lazy.isValuePresent()).isFalse();

        final IIntegerIterable previousValues = typed.query().getPreviousValues(DAYS[4], 3);
        final List<Integer> previous = typedScalars(previousValues);
        Assertions.assertThat(previous.size()).isEqualTo(3);
        Assertions.assertThat(previous.get(0)).isEqualTo(-7);
        Assertions.assertThat(previous.get(1)).isEqualTo(13);
        final List<FDate> rawKeys = new ArrayList<>();
        rawKeys.add(DAYS[0]);
        rawKeys.add(DAYS[1]);
        rawKeys.add(DAYS[2]);
        final IIntegerIterable rawValues = typed.query().getValues(rawKeys);
        final List<Integer> raw = typedScalars(rawValues);
        Assertions.assertThat(raw.size()).isEqualTo(1);
        Assertions.assertThat(raw.get(0)).isEqualTo(-7);
    }

    @Test
    public void typedPutAndMissingEntryHooksUseSentinelPresence() {
        final TypedIntegerCache typed = new TypedIntegerCache(null, true, false);
        Assertions.assertThat(typed.putEntry(DAYS[1], 0, false).isValuePresent()).isFalse();
        Assertions.assertThat(typed.getEntryIfPresentUnadjusted(DAYS[1]).isValuePresent()).isFalse();
        Assertions.assertThat(typed.putEntry(DAYS[2], -7, false).isValuePresent()).isTrue();
        Assertions.assertThat(typed.query().getValue(DAYS[2])).isEqualTo(-7);
        Assertions.assertThat(typed.putMissingEntry(DAYS[0], false).isValuePresent()).isFalse();
        Assertions.assertThat(typed.getEntryIfPresentUnadjusted(DAYS[0]).isLoaded()).isTrue();
        Assertions.assertThat(typed.size()).isEqualTo(3);
        typed.remove(DAYS[1]);
        Assertions.assertThat(typed.containsKey(DAYS[1])).isFalse();
        Assertions.assertThat(typed.size()).isEqualTo(2);
        Assertions.assertThat(typed.getShiftKeyProvider().getParent()).isSameAs(typed);
        Assertions.assertThat(typed.getExtractKeyProvider()).isNotNull();
        final IIntegerEntry empty = typed.getShiftKeyProvider()
                .putMissing(DAYS[1], DAYS[4], null, DAYS[5]);
        Assertions.assertThat(empty.isLoaded()).isFalse();
        Assertions.assertThat(empty.isValuePresent()).isFalse();
        Assertions.assertThat(empty.getValueIfPresent()).isEqualTo(Integers.DEFAULT_MISSING_VALUE);
        Assertions.assertThat(typed.getEntryIfPresentUnadjusted(DAYS[4]).isLoaded()).isFalse();
        Assertions.assertThat(typed.getShiftKeyProvider().calculateNextKey(DAYS[4])).isEqualTo(DAYS[5]);
    }

    private static class TypedIntegerCache extends AIntegerHistoricalCache {

        private final AtomicInteger loads = new AtomicInteger();
        private final Integer initialMaxSize;
        private final boolean threadSafe;
        private final boolean highConcurrency;

        TypedIntegerCache(final Integer initialMaxSize, final boolean threadSafe, final boolean highConcurrency) {
            this.initialMaxSize = initialMaxSize;
            this.threadSafe = threadSafe;
            this.highConcurrency = highConcurrency;
        }

        @Override
        protected Integer getInitialMaximumSize() {
            return initialMaxSize;
        }

        @Override
        public boolean isThreadSafe() {
            return threadSafe;
        }

        @Override
        public boolean isHighConcurrency() {
            return highConcurrency;
        }

        @Override
        protected IEvaluateIntegerFDate newLoadValue() {
            return key -> {
                loads.incrementAndGet();
                return loadPrimitive(key);
            };
        }

        IIntegerHistoricalCacheInternalMethods internalMethods() {
            return internalMethods;
        }

        @Override
        protected FDate innerCalculatePreviousKey(final FDate key) {
            if (key.equals(DAYS[1])) {
                return key;
            }
            return key.addDays(-1);
        }

        @Override
        protected FDate innerCalculateNextKey(final FDate key) {
            if (key.equals(DAYS[5])) {
                return key;
            }
            return key.addDays(1);
        }

    }

    private static class GenericIntegerOracle extends ADefaultQueryCoreHistoricalCacheTest<Integer> {
        private final ThreadLocal<FDate> requestedKey = new ThreadLocal<>();

        private final AtomicInteger loads = new AtomicInteger();
        private final Integer initialMaxSize;
        private final boolean threadSafe;
        private final boolean highConcurrency;

        GenericIntegerOracle(final Integer initialMaxSize, final boolean threadSafe, final boolean highConcurrency) {
            this.initialMaxSize = initialMaxSize;
            this.threadSafe = threadSafe;
            this.highConcurrency = highConcurrency;
        }

        @Override
        protected Integer getInitialMaximumSize() {
            return initialMaxSize;
        }

        @Override
        public boolean isThreadSafe() {
            return threadSafe;
        }

        @Override
        public boolean isHighConcurrency() {
            return highConcurrency;
        }

        @Override
        protected IEvaluateGenericFDate<Integer> newLoadValue() {
            return key -> {
                loads.incrementAndGet();
                requestedKey.set(key.asFDate());
                return loadNullable(key);
            };
        }


        @Override
        protected FDate innerExtractKey(final Integer value) {
            final FDate key = requestedKey.get();
            requestedKey.remove();
            return key;
        }

        @Override
        protected FDate innerCalculatePreviousKey(final FDate key) {
            if (key.equals(DAYS[1])) {
                return key;
            }
            return key.addDays(-1);
        }

        @Override
        protected FDate innerCalculateNextKey(final FDate key) {
            if (key.equals(DAYS[5])) {
                return key;
            }
            return key.addDays(1);
        }

    }

}
