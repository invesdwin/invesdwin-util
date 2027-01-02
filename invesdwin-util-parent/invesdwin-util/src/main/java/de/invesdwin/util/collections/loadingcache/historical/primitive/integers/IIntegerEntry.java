package de.invesdwin.util.collections.loadingcache.historical.primitive.integers;

import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.IPrimitiveHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalValue;
import de.invesdwin.util.collections.loadingcache.historical.generic.ImmutableGenericHistoricalEntry;
import de.invesdwin.util.math.Integers;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericKey;
import de.invesdwin.util.time.date.FDate;

public interface IIntegerEntry extends IGenericHistoricalValue<Integer>, IPrimitiveHistoricalEntry {

    FDate getKey();

    int getValue();

    default boolean isLoaded() {
        return true;
    }

    /**
     * Presence is derived from the missing-value sentinel: zero is absent, every nonzero integer is present.
     */
    default boolean isValuePresent() {
        return getValueIfPresent() != Integers.DEFAULT_MISSING_VALUE;
    }

    /**
     * Scalar boundary helper without forcing a lazy load; an unloaded entry is absent and surfaces as zero.
     */
    default int getValueIfPresent() {
        return getValue();
    }

    default IGenericHistoricalEntry<Integer> asBoxedEntry() {
        if (isValuePresent()) {
            return ImmutableGenericHistoricalEntry.of(getKey(), Integer.valueOf(getValue()));
        } else {
            return ImmutableGenericHistoricalEntry.of(getKey(), null);
        }
    }

    @Override
    default IGenericHistoricalEntry<Integer> asHistoricalEntry() {
        return asBoxedEntry();
    }

    static IIntegerEntry fromBoxed(final IGenericHistoricalEntry<Integer> entry) {
        if (entry == null || entry.getKey() == null) {
            return null;
        }
        final Integer boxedValue = entry.getValue();
        if (boxedValue == null) {
            return ImmutableIntegerHistoricalEntry.of(entry.getKey(), Integers.DEFAULT_MISSING_VALUE);
        }
        return ImmutableIntegerHistoricalEntry.of(entry.getKey(), boxedValue.intValue());
    }

    static IIntegerEntry valueOf(final FDate key, final int value) {
        return ImmutableIntegerHistoricalEntry.of(key, value);
    }

    static IIntegerEntry valueOfNotNullSafe(final FDate key, final int value) {
        return ImmutableIntegerHistoricalEntry.of(key, value);
    }

    static IIntegerEntry valueOf(final IEvaluateGenericKey<FDate> timeConverter, final long index,
            final int value) {
        return ImmutableIntegerHistoricalEntry.of(timeConverter.evaluateGeneric(index), value);
    }

    static IIntegerEntry valueOfNotNullSafe(final IEvaluateGenericKey<FDate> timeConverter, final long index,
            final int value) {
        return ImmutableIntegerHistoricalEntry.of(timeConverter.evaluateGeneric(index), value);
    }

    static int unwrapEntryValue(final IIntegerEntry entry) {
        if (entry == null) {
            return Integers.DEFAULT_MISSING_VALUE;
        } else {
            return entry.getValue();
        }
    }

    static FDate unwrapEntryKey(final IIntegerEntry entry) {
        if (entry == null) {
            return null;
        } else {
            return entry.getKey();
        }
    }

}
