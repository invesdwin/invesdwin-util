package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles;

import de.invesdwin.util.collections.iterable.IDoubleIterator;
import de.invesdwin.util.collections.iterable.IDoubleIterable;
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
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.DisabledDoubleHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.IDoubleHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.IDoubleHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.IDoubleHistoricalCacheQueryWithFuture;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryWithFuture;
import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.math.Doubles;
import de.invesdwin.util.math.expression.lambda.IEvaluateDoubleFDate;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDateBuilder;
import de.invesdwin.util.time.date.IFDateProvider;

@NotThreadSafe
public class DoubleHistoricalCacheTest {

    private static final FDate DAY_ZERO = FDateBuilder.newDate(1990, 1, 1);
    private static final boolean[] PRESENT = { false, true, true, false, true, true };
    private static final double[] VALUES = { 0d, 0d, -0d, Double.NaN, 1.5d, -2.5d };
    private static final FDate[] DAYS = createDays();

    private static FDate[] createDays() {
        final FDate[] days = new FDate[PRESENT.length];
        for (int i = 0; i < days.length; i++) {
            days[i] = DAY_ZERO.addDays(i);
        }
        return days;
    }

    private static Double loadNullable(final IFDateProvider key) {
        final FDate date = key.asFDate();
        for (int i = 0; i < DAYS.length; i++) {
            if (DAYS[i].equals(date)) {
                if (!PRESENT[i]) {
                    return null;
                }
                return Double.valueOf(VALUES[i]);
            }
        }
        return null;
    }

    private static double loadPrimitive(final IFDateProvider key) {
        final FDate date = key.asFDate();
        for (int i = 0; i < DAYS.length; i++) {
            if (DAYS[i].equals(date)) {
                if (!PRESENT[i]) {
                    return Double.NaN;
                }
                return VALUES[i];
            }
        }
        return Double.NaN;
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
            final GenericDoubleOracle generic = new GenericDoubleOracle(maximumSize, threadSafe, highConcurrency);
            final TypedDoubleCache typed = new TypedDoubleCache(maximumSize, threadSafe, highConcurrency);
            runParityScript(label, generic, typed);
            Assertions.assertThat(generic.loads.get()).as(label + " generic=" + generic.loads.get()
                    + " typed=" + typed.loads.get()).isGreaterThanOrEqualTo(typed.loads.get());
        }
    }

    private void runParityScript(final String label, final GenericDoubleOracle generic, final TypedDoubleCache typed) {
        final IGenericHistoricalCacheQuery<Double> gq = generic.query();
        final IDoubleHistoricalCacheQuery tq = typed.query();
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

        final IGenericHistoricalCacheQueryWithFuture<Double> gf = gq.setFutureEnabled();
        final IDoubleHistoricalCacheQueryWithFuture tf = tq.setFutureEnabled();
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
        final IGenericIterable<IGenericHistoricalEntry<Double>> genericNextEntries = gf.getNextEntries(DAYS[2], 3);
        final IGenericIterable<IDoubleEntry> typedNextEntries = tf.getNextEntries(DAYS[2], 3);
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

        assertScalar(label + " same between", gq.getPreviousValueWithSameValueBetween(DAYS[0], DAYS[4], 1.5d),
                tq.getPreviousValueWithSameValueBetween(DAYS[0], DAYS[4], 1.5d));
        Assertions.assertThat(gq.getPreviousKeyWithSameValueBetween(DAYS[0], DAYS[4], 1.5d))
                .as(label + " same key between")
                .isEqualTo(tq.getPreviousKeyWithSameValueBetween(DAYS[0], DAYS[4], 1.5d));
        assertEntry(label + " same entry between", gq.getPreviousEntryWithSameValueBetween(DAYS[0], DAYS[4], 1.5d),
                tq.getPreviousEntryWithSameValueBetween(DAYS[0], DAYS[4], 1.5d));
        assertScalar(label + " diff between", gq.getPreviousValueWithDifferentValueBetween(DAYS[0], DAYS[4], 1.5d),
                tq.getPreviousValueWithDifferentValueBetween(DAYS[0], DAYS[4], 1.5d));
        assertScalar(label + " same max shift", gq.getPreviousValueWithSameValue(DAYS[5], 3, -2.5d),
                tq.getPreviousValueWithSameValue(DAYS[5], 3, -2.5d));
        assertEntry(label + " diff max shift", gq.getPreviousEntryWithDifferentValue(DAYS[5], 2, -2.5d),
                tq.getPreviousEntryWithDifferentValue(DAYS[5], 2, -2.5d));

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

    private void assertFilteredParity(final String label, final GenericDoubleOracle generic,
            final TypedDoubleCache typed) {
        final IGenericHistoricalCacheQueryElementFilter<Double> genericFilter = (valueKey, value) -> value != null
                && value.doubleValue() >= 1.5d;
        final IDoubleHistoricalCacheQueryElementFilter typedFilter =
                (valueKey, entry) -> entry.isValuePresent() && entry.getValue() >= 1.5d;
        assertScalar(label + " filtered future", generic.query().setFutureEnabled().setElementFilter(genericFilter)
                .getNextValue(DAYS[2], 2), typed.query().setFutureEnabled().setElementFilter(typedFilter)
                        .getNextValue(DAYS[2], 2));
        final IGenericHistoricalCacheQuery<Double> genericFilteredPrev = generic.query().setElementFilter(genericFilter);
        final IDoubleHistoricalCacheQuery typedFilteredPrev = typed.query().setElementFilter(typedFilter);
        assertScalar(label + " filtered previous", genericFilteredPrev.getPreviousValue(DAYS[5], 2),
                typedFilteredPrev.getPreviousValue(DAYS[5], 2));
        assertScalar(label + " filtered previous null", genericFilteredPrev.getPreviousValue(DAYS[2], 2),
                typedFilteredPrev.getPreviousValue(DAYS[2], 2));
    }

    private void assertClampedBoundaryDuplicates(final String label, final GenericDoubleOracle generic,
            final TypedDoubleCache typed) {
        final IGenericHistoricalCacheQuery<Double> genericQuery = generic.query();
        final IDoubleHistoricalCacheQuery typedQuery = typed.query();
        assertEntryScalarList(label + " clamped previous entries", genericQuery.getPreviousEntries(DAYS[1], 4),
                typedQuery.getPreviousEntries(DAYS[1], 4));
        final List<Double> genericPrevious = normalizeGenericScalars(genericQuery.getPreviousValues(DAYS[1], 4));
        final List<Double> typedPrevious = typedScalars(typedQuery.getPreviousValues(DAYS[1], 4));
        Assertions.assertThat(genericPrevious.size()).as(label + " generic clamped previous size").isEqualTo(1);
        Assertions.assertThat(typedPrevious.size()).as(label + " typed clamped previous size").isEqualTo(1);
        assertScalarList(label + " clamped previous values", genericPrevious, typedPrevious);
        final IGenericHistoricalCacheQueryWithFuture<Double> genericFuture = genericQuery.setFutureEnabled();
        final IDoubleHistoricalCacheQueryWithFuture typedFuture = typedQuery.setFutureEnabled();
        assertEntryScalarList(label + " clamped next entries", genericFuture.getNextEntries(DAYS[5], 4),
                typedFuture.getNextEntries(DAYS[5], 4));
        Assertions.assertThat(Lists.toListWithoutHasNext(genericFuture.getNextValues(DAYS[5], 4))).as(label + " generic clamped next size")
                .hasSize(1);
        final List<Double> genericNext = normalizeGenericScalars(genericFuture.getNextValues(DAYS[5], 4));
        final List<Double> typedNext = typedScalars(typedFuture.getNextValues(DAYS[5], 4));
        Assertions.assertThat(typedNext.size()).as(label + " typed clamped next size").isEqualTo(1);
        assertScalarList(label + " clamped next values", genericNext, typedNext);
    }

    private static void assertEntry(final String label, final IGenericHistoricalEntry<Double> genericEntry,
            final IDoubleEntry typedEntry) {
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

    private static void assertEntryScalar(final String label, final IGenericHistoricalEntry<Double> genericEntry,
            final IDoubleEntry typedEntry) {
        final Double genericValue = genericEntry == null ? null : genericEntry.getValue();
        final double typedValue = typedEntry == null || !typedEntry.isValuePresent() ? Double.NaN
                : typedEntry.getValue();
        assertScalar(label, genericValue, typedValue);
    }

    private static void assertScalar(final String label, final Double genericValue, final double typedValue) {
        final double normalized = Doubles.nullToNan(genericValue);
        Assertions.assertThat(Objects.equals(normalized, typedValue)).as(label + " generic=" + normalized
                + " typed=" + typedValue).isTrue();
    }

    private static void assertEntryScalarList(final String label,
            final IGenericIterable<IGenericHistoricalEntry<Double>> genericEntries,
            final IGenericIterable<IDoubleEntry> typedEntries) {
        final List<Double> genericScalars = normalizeGenericEntries(genericEntries);
        final List<Double> typedScalars = typedEntryScalars(typedEntries);
        assertScalarList(label, genericScalars, typedScalars);
    }

    private static List<Double> normalizeGenericEntries(
            final IGenericIterable<IGenericHistoricalEntry<Double>> entries) {
        final List<Double> scalars = new ArrayList<>();
        if (entries == null) {
            return scalars;
        }
        try (IGenericIterator<IGenericHistoricalEntry<Double>> iterator = entries.iterator()) {
            while (iterator.hasNext()) {
                final IGenericHistoricalEntry<Double> entry = iterator.next();
                final Double value = entry == null || entry.getValue() == null ? null : entry.getValue();
                scalars.add(Doubles.nullToNan(value));
            }
        }
        return scalars;
    }

    private static List<Double> normalizeGenericScalars(final IGenericIterable<Double> values) {
        final List<Double> scalars = new ArrayList<>();
        try (IGenericIterator<Double> iterator = values.iterator()) {
            while (iterator.hasNext()) {
                scalars.add(Doubles.nullToNan(iterator.next()));
            }
        }
        return scalars;
    }

    private static List<Double> typedEntryScalars(final IGenericIterable<IDoubleEntry> entries) {
        final List<Double> scalars = new ArrayList<>();
        if (entries == null) {
            return scalars;
        }
        try (IGenericIterator<IDoubleEntry> iterator = entries.iterator()) {
            while (iterator.hasNext()) {
                final IDoubleEntry entry = iterator.next();
                scalars.add(Double.valueOf(entry == null || !entry.isValuePresent() ? Double.NaN
                        : entry.getValue()));
            }
        }
        return scalars;
    }

    private static List<Double> typedScalars(final IDoubleIterable values) {
        final List<Double> scalars = new ArrayList<>();
        try (IDoubleIterator iterator = values.iterator()) {
            while (iterator.hasNext()) {
                scalars.add(Double.valueOf(iterator.next()));
            }
        }
        return scalars;
    }

    private static void assertScalarList(final String label, final List<Double> expected, final List<Double> actual) {
        Assertions.assertThat(actual.size()).as(label + " scalar list size").isEqualTo(expected.size());
        for (int i = 0; i < expected.size(); i++) {
            Assertions.assertThat(Objects.equals(expected.get(i).doubleValue(), actual.get(i).doubleValue()))
                    .as(label + " scalar list index " + i).isTrue();
        }
    }

    @Test
    public void typedEntriesDerivePresenceFromMissingSentinel() {
        final FDate key = DAY_ZERO;
        final ImmutableDoubleHistoricalEntry zero = ImmutableDoubleHistoricalEntry.of(key, 0d);
        Assertions.assertThat(zero.isLoaded()).isTrue();
        Assertions.assertThat(zero.isValuePresent()).isTrue();
        Assertions.assertThat(zero.getValue()).isEqualTo(0d);
        final ImmutableDoubleHistoricalEntry negZero = ImmutableDoubleHistoricalEntry.of(key, -0d);
        Assertions.assertThat(Objects.equals(zero.getValue(), negZero.getValue())).isFalse();
        final ImmutableDoubleHistoricalEntry nan = ImmutableDoubleHistoricalEntry.of(key, Double.NaN);
        Assertions.assertThat(nan.isValuePresent()).isFalse();
        Assertions.assertThat(Double.isNaN(nan.getValue())).isTrue();
        final ImmutableDoubleHistoricalEntry loadedMissing = ImmutableDoubleHistoricalEntry.ofMissing(key);
        Assertions.assertThat(loadedMissing.isLoaded()).isTrue();
        Assertions.assertThat(loadedMissing.isValuePresent()).isFalse();
        Assertions.assertThat(Double.isNaN(loadedMissing.getValue())).isTrue();
        Assertions.assertThat(loadedMissing.asBoxedEntry().getValue()).isNull();
        Assertions.assertThat(nan.asBoxedEntry().getValue()).isNull();

        final IDoubleHistoricalCacheQueryElementFilter disabled = DisabledDoubleHistoricalCacheQueryElementFilter
                .getInstance();
        Assertions.assertThat(disabled.isValid(key, loadedMissing)).isTrue();
        final ImmutableDoubleHistoricalEntry ghost = ImmutableDoubleHistoricalEntry.ofMissing(key);
        Assertions.assertThat(ghost.isValuePresent()).isFalse();

        final TypedDoubleCache typed = new TypedDoubleCache(null, true, false);
        final IDoubleHistoricalCacheQuery query = typed.query();
        final IDoubleEntry typedNull = query.getEntry(DAYS[0]);
        Assertions.assertThat(typedNull).isNull();
        Assertions.assertThat(typed.getEntryIfPresentUnadjusted(DAYS[0])).isNotNull();
        Assertions.assertThat(typed.containsKey(DAYS[0])).isTrue();
        Assertions.assertThat(typed.size()).isEqualTo(1);
        final IDoubleEntry typedZero = query.getEntry(DAYS[1]);
        Assertions.assertThat(typedZero.isValuePresent()).isTrue();
        Assertions.assertThat(typedZero.getValue()).isEqualTo(0d);
        final IDoubleEntry typedNan = query.getEntry(DAYS[3]);
        Assertions.assertThat(typedNan).isNull();
        Assertions.assertThat(Double.isNaN(query.getValue(DAYS[3]))).isTrue();
        final IDoubleEntry typedNegZero = query.getEntry(DAYS[2]);
        Assertions.assertThat(typedNegZero.isValuePresent()).isTrue();
        Assertions.assertThat(Objects.equals(typedZero.getValue(), typedNegZero.getValue())).isFalse();

        final IDoubleHistoricalCacheQueryElementFilter selectiveDisableTyped = new IDoubleHistoricalCacheQueryElementFilter() {
            @Override
            public boolean isValid(final FDate valueKey, final IDoubleEntry entry) {
                return false;
            }

            @Override
            public boolean isDisabled() {
                return true;
            }
        };
        query.setElementFilter(selectiveDisableTyped);
        final IDoubleEntry unfilteredByPredicate = query.getEntry(DAYS[4]);
        Assertions.assertThat(unfilteredByPredicate).isNotNull();
        Assertions.assertThat(unfilteredByPredicate.getValue()).isEqualTo(1.5d);

        final IndexedDoubleHistoricalEntry lazy = new IndexedDoubleHistoricalEntry(typed.internalMethods(), DAYS[4]);
        Assertions.assertThat(lazy.isLoaded()).isFalse();
        Assertions.assertThat(lazy.isValuePresent()).isFalse();
        Assertions.assertThat(lazy.isLoadedMissing()).isFalse();
        Assertions.assertThat(Double.isNaN(lazy.getValueIfPresent())).isTrue();
        lazy.setValue(typed.internalMethods(), DAYS[4], 0d);
        Assertions.assertThat(lazy.isLoaded()).isTrue();
        Assertions.assertThat(lazy.isValuePresent()).isTrue();
        Assertions.assertThat(lazy.isLoadedMissing()).isFalse();
        lazy.setValue(typed.internalMethods(), DAYS[4], Double.NaN);
        Assertions.assertThat(Double.isNaN(lazy.getValue())).isTrue();
        Assertions.assertThat(lazy.isLoadedMissing()).isTrue();
        lazy.setLoadedMissing(typed.internalMethods(), DAYS[4]);
        Assertions.assertThat(lazy.isLoaded()).isTrue();
        Assertions.assertThat(lazy.isValuePresent()).isFalse();
        Assertions.assertThat(lazy.isLoadedMissing()).isTrue();

        final IDoubleIterable previousValues = typed.query().getPreviousValues(DAYS[4], 3);
        final List<Double> previous = typedScalars(previousValues);
        Assertions.assertThat(previous.size()).isEqualTo(1);
        Assertions.assertThat(previous.get(0)).isEqualTo(1.5d);
        final List<FDate> rawKeys = new ArrayList<>();
        rawKeys.add(DAYS[0]);
        rawKeys.add(DAYS[1]);
        rawKeys.add(DAYS[3]);
        final IDoubleIterable rawValues = typed.query().getValues(rawKeys);
        final List<Double> raw = typedScalars(rawValues);
        Assertions.assertThat(raw.size()).isEqualTo(1);
        Assertions.assertThat(raw.get(0)).isEqualTo(0d);
    }

    @Test
    public void typedPutAndMissingEntryHooksUseSentinelPresence() {
        final TypedDoubleCache typed = new TypedDoubleCache(null, true, false);
        Assertions.assertThat(typed.putEntry(DAYS[1], 0d, false).isValuePresent()).isTrue();
        Assertions.assertThat(typed.getEntryIfPresentUnadjusted(DAYS[1]).isValuePresent()).isTrue();
        Assertions.assertThat(typed.putEntry(DAYS[3], Double.NaN, false).isValuePresent()).isFalse();
        Assertions.assertThat(Double.isNaN(typed.query().getValue(DAYS[3]))).isTrue();
        Assertions.assertThat(typed.putMissingEntry(DAYS[0], false).isValuePresent()).isFalse();
        Assertions.assertThat(typed.getEntryIfPresentUnadjusted(DAYS[0]).isLoaded()).isTrue();
        Assertions.assertThat(typed.size()).isEqualTo(3);
        typed.remove(DAYS[1]);
        Assertions.assertThat(typed.containsKey(DAYS[1])).isFalse();
        Assertions.assertThat(typed.size()).isEqualTo(2);
        Assertions.assertThat(typed.getShiftKeyProvider().getParent()).isSameAs(typed);
        Assertions.assertThat(typed.getExtractKeyProvider()).isNotNull();
        final IDoubleEntry empty = typed.getShiftKeyProvider()
                .putMissing(DAYS[1], DAYS[4], null, DAYS[5]);
        Assertions.assertThat(empty.isLoaded()).isFalse();
        Assertions.assertThat(empty.isValuePresent()).isFalse();
        Assertions.assertThat(Double.isNaN(empty.getValueIfPresent())).isTrue();
        Assertions.assertThat(typed.getEntryIfPresentUnadjusted(DAYS[4]).isLoaded()).isFalse();
        Assertions.assertThat(typed.getShiftKeyProvider().calculateNextKey(DAYS[4])).isEqualTo(DAYS[5]);
    }

    @Test
    public void valueMatchingKeepsBoxedSignedZeroSemantics() {
        final TypedDoubleCache typed = new TypedDoubleCache(null, true, false);
        final IDoubleHistoricalCacheQuery query = typed.query();
        final long negativeZeroBits = Double.doubleToRawLongBits(-0d);
        final long positiveZeroBits = Double.doubleToRawLongBits(0d);
        Assertions.assertThat(Double.doubleToRawLongBits(query.getPreviousValueWithDifferentValue(DAYS[2], 1, 0d)))
                .as("negative zero differs from positive zero")
                .isEqualTo(negativeZeroBits);
        Assertions.assertThat(Double.doubleToRawLongBits(query.getPreviousValueWithSameValue(DAYS[2], 1, 0d)))
                .as("positive zero found behind negative zero")
                .isEqualTo(positiveZeroBits);
        Assertions.assertThat(Double.doubleToRawLongBits(query.getPreviousValueWithDifferentValue(DAYS[2], 1, -0d)))
                .as("positive zero differs from negative zero")
                .isEqualTo(positiveZeroBits);
        Assertions.assertThat(Double.doubleToRawLongBits(query.getPreviousValueWithSameValue(DAYS[2], 1, -0d)))
                .as("negative zero matches itself")
                .isEqualTo(negativeZeroBits);
    }

    @Test
    public void genericElementFilterIsDisabledPredicateSkipsFiltering() {
        final GenericDoubleOracle generic = new GenericDoubleOracle(null, true, false);
        final IGenericHistoricalCacheQueryElementFilter<Double> selectiveDisable = new IGenericHistoricalCacheQueryElementFilter<Double>() {
            @Override
            public boolean isValid(final FDate valueKey, final Double value) {
                return false;
            }

            @Override
            public boolean isDisabled() {
                return true;
            }
        };
        final IGenericHistoricalCacheQuery<Double> query = generic.query();
        query.setElementFilter(selectiveDisable);
        Assertions.assertThat(query.getEntry(DAYS[4])).isNotNull();
        Assertions.assertThat(query.getValue(DAYS[4])).isEqualTo(1.5d);
    }

    private static class TypedDoubleCache extends ADoubleHistoricalCache {

        private final AtomicInteger loads = new AtomicInteger();
        private final Integer initialMaxSize;
        private final boolean threadSafe;
        private final boolean highConcurrency;

        TypedDoubleCache(final Integer initialMaxSize, final boolean threadSafe, final boolean highConcurrency) {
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
        protected IEvaluateDoubleFDate newLoadValue() {
            return key -> {
                loads.incrementAndGet();
                return loadPrimitive(key);
            };
        }

        IDoubleHistoricalCacheInternalMethods internalMethods() {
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

    private static class GenericDoubleOracle extends ADefaultQueryCoreHistoricalCacheTest<Double> {

        private final AtomicInteger loads = new AtomicInteger();
        private final Integer initialMaxSize;
        private final boolean threadSafe;
        private final boolean highConcurrency;

        GenericDoubleOracle(final Integer initialMaxSize, final boolean threadSafe, final boolean highConcurrency) {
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
        protected IEvaluateGenericFDate<Double> newLoadValue() {
            return key -> {
                loads.incrementAndGet();
                return loadNullable(key);
            };
        }


        @Override
        protected FDate innerExtractKey(final Double value) {
            for (int i = 0; i < DAYS.length; i++) {
                if (PRESENT[i] && Objects.equals(VALUES[i], value.doubleValue())) {
                    return DAYS[i];
                }
            }
            throw new IllegalStateException("unknown fixture value: " + value);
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
