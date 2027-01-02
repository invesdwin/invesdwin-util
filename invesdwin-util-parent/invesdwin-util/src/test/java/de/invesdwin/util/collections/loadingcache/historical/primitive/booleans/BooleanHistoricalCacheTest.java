package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans;

import de.invesdwin.util.collections.iterable.IBooleanIterator;
import de.invesdwin.util.collections.iterable.IBooleanIterable;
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
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query.DisabledBooleanHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query.IBooleanHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query.IBooleanHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query.IBooleanHistoricalCacheQueryWithFuture;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryWithFuture;
import de.invesdwin.util.math.Booleans;
import de.invesdwin.util.math.expression.lambda.IEvaluateBooleanFDate;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDateBuilder;
import de.invesdwin.util.time.date.IFDateProvider;

@NotThreadSafe
public class BooleanHistoricalCacheTest {

    private static final FDate DAY_ZERO = FDateBuilder.newDate(1990, 1, 1);
    private static final boolean[] PRESENT = { false, false, false, true, false, true };
    private static final boolean[] VALUES = { false, false, false, true, false, true };
    private static final FDate[] DAYS = createDays();

    private static FDate[] createDays() {
        final FDate[] days = new FDate[PRESENT.length];
        for (int i = 0; i < days.length; i++) {
            days[i] = DAY_ZERO.addDays(i);
        }
        return days;
    }

    private static Boolean loadNullable(final IFDateProvider key) {
        final FDate date = key.asFDate();
        for (int i = 0; i < DAYS.length; i++) {
            if (DAYS[i].equals(date)) {
                if (!PRESENT[i]) {
                    return null;
                }
                return Boolean.valueOf(VALUES[i]);
            }
        }
        return null;
    }

    private static boolean loadPrimitive(final IFDateProvider key) {
        final FDate date = key.asFDate();
        for (int i = 0; i < DAYS.length; i++) {
            if (DAYS[i].equals(date)) {
                if (!PRESENT[i]) {
                    return Booleans.DEFAULT_MISSING_VALUE;
                }
                return VALUES[i];
            }
        }
        return Booleans.DEFAULT_MISSING_VALUE;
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
            final GenericBooleanOracle generic = new GenericBooleanOracle(maximumSize, threadSafe, highConcurrency);
            final TypedBooleanCache typed = new TypedBooleanCache(maximumSize, threadSafe, highConcurrency);
            runParityScript(label, generic, typed);
            Assertions.assertThat(generic.loads.get()).as(label + " generic=" + generic.loads.get()
                    + " typed=" + typed.loads.get()).isGreaterThanOrEqualTo(typed.loads.get());
        }
    }

    private void runParityScript(final String label, final GenericBooleanOracle generic, final TypedBooleanCache typed) {
        final IGenericHistoricalCacheQuery<Boolean> gq = generic.query();
        final IBooleanHistoricalCacheQuery tq = typed.query();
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

        final IGenericHistoricalCacheQueryWithFuture<Boolean> gf = gq.setFutureEnabled();
        final IBooleanHistoricalCacheQueryWithFuture tf = tq.setFutureEnabled();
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
        final IGenericIterable<IGenericHistoricalEntry<Boolean>> genericNextEntries = gf.getNextEntries(DAYS[2], 3);
        final IGenericIterable<IBooleanEntry> typedNextEntries = tf.getNextEntries(DAYS[2], 3);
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

        assertScalar(label + " same between", gq.getPreviousValueWithSameValueBetween(DAYS[0], DAYS[4], true),
                tq.getPreviousValueWithSameValueBetween(DAYS[0], DAYS[4], true));
        Assertions.assertThat(gq.getPreviousKeyWithSameValueBetween(DAYS[0], DAYS[4], true))
                .as(label + " same key between")
                .isEqualTo(tq.getPreviousKeyWithSameValueBetween(DAYS[0], DAYS[4], true));
        assertEntry(label + " same entry between", gq.getPreviousEntryWithSameValueBetween(DAYS[0], DAYS[4], true),
                tq.getPreviousEntryWithSameValueBetween(DAYS[0], DAYS[4], true));
        assertScalar(label + " diff between", gq.getPreviousValueWithDifferentValueBetween(DAYS[0], DAYS[4], true),
                tq.getPreviousValueWithDifferentValueBetween(DAYS[0], DAYS[4], true));
        assertScalar(label + " same max shift", gq.getPreviousValueWithSameValue(DAYS[5], 3, true),
                tq.getPreviousValueWithSameValue(DAYS[5], 3, true));
        assertEntry(label + " diff max shift", gq.getPreviousEntryWithDifferentValue(DAYS[5], 2, true),
                tq.getPreviousEntryWithDifferentValue(DAYS[5], 2, true));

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

    private void assertFilteredParity(final String label, final GenericBooleanOracle generic,
            final TypedBooleanCache typed) {
        final IGenericHistoricalCacheQueryElementFilter<Boolean> genericFilter = (valueKey, value) -> value != null
                && value.booleanValue();
        final IBooleanHistoricalCacheQueryElementFilter typedFilter =
                (valueKey, entry) -> entry.isValuePresent() && entry.getValue();
        assertScalar(label + " filtered future", generic.query().setFutureEnabled().setElementFilter(genericFilter)
                .getNextValue(DAYS[2], 2), typed.query().setFutureEnabled().setElementFilter(typedFilter)
                        .getNextValue(DAYS[2], 2));
        final IGenericHistoricalCacheQuery<Boolean> genericFilteredPrev = generic.query().setElementFilter(genericFilter);
        final IBooleanHistoricalCacheQuery typedFilteredPrev = typed.query().setElementFilter(typedFilter);
        assertScalar(label + " filtered previous", genericFilteredPrev.getPreviousValue(DAYS[5], 2),
                typedFilteredPrev.getPreviousValue(DAYS[5], 2));
        assertScalar(label + " filtered previous null", genericFilteredPrev.getPreviousValue(DAYS[2], 2),
                typedFilteredPrev.getPreviousValue(DAYS[2], 2));
    }

    private void assertClampedBoundaryDuplicates(final String label, final GenericBooleanOracle generic,
            final TypedBooleanCache typed) {
        final IGenericHistoricalCacheQuery<Boolean> genericQuery = generic.query();
        final IBooleanHistoricalCacheQuery typedQuery = typed.query();
        assertEntryScalarList(label + " clamped previous entries", genericQuery.getPreviousEntries(DAYS[1], 4),
                typedQuery.getPreviousEntries(DAYS[1], 4));
        final List<Boolean> genericPrevious = normalizeGenericScalars(genericQuery.getPreviousValues(DAYS[1], 4));
        final List<Boolean> typedPrevious = typedScalars(typedQuery.getPreviousValues(DAYS[1], 4));
        Assertions.assertThat(genericPrevious.size()).as(label + " generic clamped previous size").isEqualTo(0);
        Assertions.assertThat(typedPrevious.size()).as(label + " typed clamped previous size").isEqualTo(0);
        assertScalarList(label + " clamped previous values", genericPrevious, typedPrevious);
        assertEntryScalarList(label + " present clamped previous entries", genericQuery.getPreviousEntries(DAYS[3], 4),
                typedQuery.getPreviousEntries(DAYS[3], 4));
        final List<Boolean> genericPresentPrevious = normalizeGenericScalars(genericQuery.getPreviousValues(DAYS[3], 4));
        final List<Boolean> typedPresentPrevious = typedScalars(typedQuery.getPreviousValues(DAYS[3], 4));
        assertScalarList(label + " present clamped previous values", genericPresentPrevious, typedPresentPrevious);
        final IGenericHistoricalCacheQueryWithFuture<Boolean> genericFuture = genericQuery.setFutureEnabled();
        final IBooleanHistoricalCacheQueryWithFuture typedFuture = typedQuery.setFutureEnabled();
        assertEntryScalarList(label + " clamped next entries", genericFuture.getNextEntries(DAYS[5], 4),
                typedFuture.getNextEntries(DAYS[5], 4));
        Assertions.assertThat(Lists.toListWithoutHasNext(genericFuture.getNextValues(DAYS[5], 4))).as(label + " generic clamped next size")
                .hasSize(1);
        final List<Boolean> genericNext = normalizeGenericScalars(genericFuture.getNextValues(DAYS[5], 4));
        final List<Boolean> typedNext = typedScalars(typedFuture.getNextValues(DAYS[5], 4));
        Assertions.assertThat(typedNext.size()).as(label + " typed clamped next size").isEqualTo(1);
        assertScalarList(label + " clamped next values", genericNext, typedNext);
    }

    private static void assertEntry(final String label, final IGenericHistoricalEntry<Boolean> genericEntry,
            final IBooleanEntry typedEntry) {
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

    private static void assertEntryScalar(final String label, final IGenericHistoricalEntry<Boolean> genericEntry,
            final IBooleanEntry typedEntry) {
        final Boolean genericValue = genericEntry == null ? null : genericEntry.getValue();
        final boolean typedValue = typedEntry == null || !typedEntry.isValuePresent() ? Booleans.DEFAULT_MISSING_VALUE
                : typedEntry.getValue();
        assertScalar(label, genericValue, typedValue);
    }

    private static void assertScalar(final String label, final Boolean genericValue, final boolean typedValue) {
        final boolean normalized = Booleans.nullToFalse(genericValue);
        Assertions.assertThat(normalized == typedValue).as(label + " generic=" + normalized
                + " typed=" + typedValue).isTrue();
    }

    private static void assertEntryScalarList(final String label,
            final IGenericIterable<IGenericHistoricalEntry<Boolean>> genericEntries,
            final IGenericIterable<IBooleanEntry> typedEntries) {
        final List<Boolean> genericScalars = normalizeGenericEntries(genericEntries);
        final List<Boolean> typedScalars = typedEntryScalars(typedEntries);
        assertScalarList(label, genericScalars, typedScalars);
    }

    private static List<Boolean> normalizeGenericEntries(
            final IGenericIterable<IGenericHistoricalEntry<Boolean>> entries) {
        final List<Boolean> scalars = new ArrayList<>();
        if (entries == null) {
            return scalars;
        }
        try (IGenericIterator<IGenericHistoricalEntry<Boolean>> iterator = entries.iterator()) {
            while (iterator.hasNext()) {
                final IGenericHistoricalEntry<Boolean> entry = iterator.next();
                final Boolean value = entry == null || entry.getValue() == null ? null : entry.getValue();
                scalars.add(Booleans.nullToFalse(value));
            }
        }
        return scalars;
    }

    private static List<Boolean> normalizeGenericScalars(final IGenericIterable<Boolean> values) {
        final List<Boolean> scalars = new ArrayList<>();
        try (IGenericIterator<Boolean> iterator = values.iterator()) {
            while (iterator.hasNext()) {
                scalars.add(Booleans.nullToFalse(iterator.next()));
            }
        }
        return scalars;
    }

    private static List<Boolean> typedEntryScalars(final IGenericIterable<IBooleanEntry> entries) {
        final List<Boolean> scalars = new ArrayList<>();
        if (entries == null) {
            return scalars;
        }
        try (IGenericIterator<IBooleanEntry> iterator = entries.iterator()) {
            while (iterator.hasNext()) {
                final IBooleanEntry entry = iterator.next();
                scalars.add(Boolean.valueOf(entry == null || !entry.isValuePresent() ? Booleans.DEFAULT_MISSING_VALUE
                        : entry.getValue()));
            }
        }
        return scalars;
    }

    private static List<Boolean> typedScalars(final IBooleanIterable values) {
        final List<Boolean> scalars = new ArrayList<>();
        try (IBooleanIterator iterator = values.iterator()) {
            while (iterator.hasNext()) {
                scalars.add(Boolean.valueOf(iterator.next()));
            }
        }
        return scalars;
    }

    private static void assertScalarList(final String label, final List<Boolean> expected, final List<Boolean> actual) {
        Assertions.assertThat(actual.size()).as(label + " scalar list size").isEqualTo(expected.size());
        for (int i = 0; i < expected.size(); i++) {
            Assertions.assertThat(expected.get(i).booleanValue() == actual.get(i).booleanValue())
                    .as(label + " scalar list index " + i).isTrue();
        }
    }

    @Test
    public void typedEntriesDerivePresenceFromMissingSentinel() {
        final FDate key = DAY_ZERO;
        final ImmutableBooleanHistoricalEntry falseEntry = ImmutableBooleanHistoricalEntry.of(key, false);
        Assertions.assertThat(falseEntry.isLoaded()).isTrue();
        Assertions.assertThat(falseEntry.isValuePresent()).isFalse();
        Assertions.assertThat(falseEntry.getValue()).isFalse();
        final ImmutableBooleanHistoricalEntry trueEntry = ImmutableBooleanHistoricalEntry.of(key, true);
        Assertions.assertThat(trueEntry.getValue()).isTrue();
        Assertions.assertThat(trueEntry.equals(falseEntry)).isFalse();
        final ImmutableBooleanHistoricalEntry loadedMissing = ImmutableBooleanHistoricalEntry.ofMissing(key);
        Assertions.assertThat(loadedMissing.isLoaded()).isTrue();
        Assertions.assertThat(loadedMissing.isValuePresent()).isFalse();
        Assertions.assertThat(loadedMissing.getValue()).isEqualTo(Booleans.DEFAULT_MISSING_VALUE);
        Assertions.assertThat(loadedMissing.asBoxedEntry().getValue()).isNull();
        Assertions.assertThat(falseEntry.asBoxedEntry().getValue()).isNull();

        final IBooleanHistoricalCacheQueryElementFilter disabled = DisabledBooleanHistoricalCacheQueryElementFilter
                .getInstance();
        Assertions.assertThat(disabled.isValid(key, loadedMissing)).isTrue();
        final ImmutableBooleanHistoricalEntry ghost = ImmutableBooleanHistoricalEntry.ofMissing(key);
        Assertions.assertThat(ghost.isValuePresent()).isFalse();

        final TypedBooleanCache typed = new TypedBooleanCache(null, true, false);
        final IBooleanHistoricalCacheQuery query = typed.query();
        final IBooleanEntry typedNull = query.getEntry(DAYS[0]);
        Assertions.assertThat(typedNull).isNull();
        Assertions.assertThat(typed.getEntryIfPresentUnadjusted(DAYS[0])).isNotNull();
        Assertions.assertThat(typed.containsKey(DAYS[0])).isTrue();
        Assertions.assertThat(typed.size()).isEqualTo(1);
        final IBooleanEntry typedFalse = query.getEntry(DAYS[1]);
        Assertions.assertThat(typedFalse).isNull();
        final IBooleanEntry typedTrue = query.getEntry(DAYS[3]);
        Assertions.assertThat(typedTrue.isValuePresent()).isTrue();
        Assertions.assertThat(typedTrue.getValue()).isTrue();
        Assertions.assertThat(query.getValue(DAYS[3])).isTrue();
        Assertions.assertThat(query.getValue(DAYS[1])).isFalse();

        final IndexedBooleanHistoricalEntry lazy = new IndexedBooleanHistoricalEntry(typed.internalMethods(), DAYS[4]);
        Assertions.assertThat(lazy.isLoaded()).isFalse();
        Assertions.assertThat(lazy.isValuePresent()).isFalse();
        Assertions.assertThat(lazy.getValueIfPresent()).isEqualTo(Booleans.DEFAULT_MISSING_VALUE);
        lazy.setValue(typed.internalMethods(), DAYS[4], false);
        Assertions.assertThat(lazy.isLoaded()).isTrue();
        Assertions.assertThat(lazy.isValuePresent()).isFalse();
        Assertions.assertThat(lazy.getValue()).isFalse();
        lazy.setValue(typed.internalMethods(), DAYS[4], true);
        Assertions.assertThat(lazy.getValue()).isTrue();
        lazy.setLoadedMissing(typed.internalMethods(), DAYS[4]);
        Assertions.assertThat(lazy.isLoaded()).isTrue();
        Assertions.assertThat(lazy.isValuePresent()).isFalse();

        final IBooleanIterable previousValues = typed.query().getPreviousValues(DAYS[3], 3);
        final List<Boolean> previous = typedScalars(previousValues);
        Assertions.assertThat(previous.size()).isEqualTo(1);
        Assertions.assertThat(previous.get(0)).isTrue();
        final List<FDate> rawKeys = new ArrayList<>();
        rawKeys.add(DAYS[0]);
        rawKeys.add(DAYS[1]);
        rawKeys.add(DAYS[3]);
        final List<Boolean> raw = typedScalars(typed.query().getValues(rawKeys));
        Assertions.assertThat(raw.size()).isEqualTo(1);
        Assertions.assertThat(raw.get(0)).isTrue();
    }

    @Test
    public void typedPutAndMissingEntryHooksUseSentinelPresence() {
        final TypedBooleanCache typed = new TypedBooleanCache(null, true, false);
        Assertions.assertThat(typed.putEntry(DAYS[1], false, false).isValuePresent()).isFalse();
        Assertions.assertThat(typed.getEntryIfPresentUnadjusted(DAYS[1]).isValuePresent()).isFalse();
        Assertions.assertThat(typed.putEntry(DAYS[3], true, false).isValuePresent()).isTrue();
        Assertions.assertThat(typed.query().getValue(DAYS[3])).isTrue();
        Assertions.assertThat(typed.putMissingEntry(DAYS[0], false).isValuePresent()).isFalse();
        Assertions.assertThat(typed.getEntryIfPresentUnadjusted(DAYS[0]).isLoaded()).isTrue();
        Assertions.assertThat(typed.size()).isEqualTo(3);
        typed.remove(DAYS[1]);
        Assertions.assertThat(typed.containsKey(DAYS[1])).isFalse();
        Assertions.assertThat(typed.size()).isEqualTo(2);
        Assertions.assertThat(typed.getShiftKeyProvider().getParent()).isSameAs(typed);
        Assertions.assertThat(typed.getExtractKeyProvider()).isNotNull();
        final IBooleanEntry empty = typed.getShiftKeyProvider()
                .putMissing(DAYS[1], DAYS[4], null, DAYS[5]);
        Assertions.assertThat(empty.isLoaded()).isFalse();
        Assertions.assertThat(empty.isValuePresent()).isFalse();
        Assertions.assertThat(empty.getValueIfPresent()).isEqualTo(Booleans.DEFAULT_MISSING_VALUE);
        Assertions.assertThat(typed.getEntryIfPresentUnadjusted(DAYS[4]).isLoaded()).isFalse();
        Assertions.assertThat(typed.getShiftKeyProvider().calculateNextKey(DAYS[4])).isEqualTo(DAYS[5]);
    }

    private static class TypedBooleanCache extends ABooleanHistoricalCache {

        private final AtomicInteger loads = new AtomicInteger();
        private final Integer initialMaxSize;
        private final boolean threadSafe;
        private final boolean highConcurrency;

        TypedBooleanCache(final Integer initialMaxSize, final boolean threadSafe, final boolean highConcurrency) {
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
        protected IEvaluateBooleanFDate newLoadValue() {
            return key -> {
                loads.incrementAndGet();
                return loadPrimitive(key);
            };
        }

        IBooleanHistoricalCacheInternalMethods internalMethods() {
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

    private static class GenericBooleanOracle extends ADefaultQueryCoreHistoricalCacheTest<Boolean> {
        private final ThreadLocal<FDate> requestedKey = new ThreadLocal<>();

        private final AtomicInteger loads = new AtomicInteger();
        private final Integer initialMaxSize;
        private final boolean threadSafe;
        private final boolean highConcurrency;

        GenericBooleanOracle(final Integer initialMaxSize, final boolean threadSafe, final boolean highConcurrency) {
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
        protected IEvaluateGenericFDate<Boolean> newLoadValue() {
            return key -> {
                loads.incrementAndGet();
                requestedKey.set(key.asFDate());
                return loadNullable(key);
            };
        }


        @Override
        protected FDate innerExtractKey(final Boolean value) {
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
