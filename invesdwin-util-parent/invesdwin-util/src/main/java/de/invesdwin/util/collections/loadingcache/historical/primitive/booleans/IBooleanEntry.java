package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans;

import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.IPrimitiveHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalValue;
import de.invesdwin.util.collections.loadingcache.historical.generic.ImmutableGenericHistoricalEntry;
import de.invesdwin.util.math.Booleans;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericKey;
import de.invesdwin.util.time.date.FDate;

public interface IBooleanEntry extends IGenericHistoricalValue<Boolean>, IPrimitiveHistoricalEntry {

    FDate getKey();

    boolean getValue();

    default boolean isLoaded() {
        return true;
    }

    /**
     * Presence is derived from the missing-value sentinel: false is absent, true is present.
     */
    default boolean isValuePresent() {
        return getValueIfPresent() != Booleans.DEFAULT_MISSING_VALUE;
    }

    /**
     * Scalar boundary helper without forcing a lazy load; an unloaded entry is absent and surfaces as false.
     */
    default boolean getValueIfPresent() {
        return getValue();
    }

    default IGenericHistoricalEntry<Boolean> asBoxedEntry() {
        if (isValuePresent()) {
            return ImmutableGenericHistoricalEntry.of(getKey(), Boolean.valueOf(getValue()));
        } else {
            return ImmutableGenericHistoricalEntry.of(getKey(), null);
        }
    }

    @Override
    default IGenericHistoricalEntry<Boolean> asHistoricalEntry() {
        return asBoxedEntry();
    }

    static IBooleanEntry fromBoxed(final IGenericHistoricalEntry<Boolean> entry) {
        if (entry == null || entry.getKey() == null) {
            return null;
        }
        final Boolean boxedValue = entry.getValue();
        if (boxedValue == null) {
            return ImmutableBooleanHistoricalEntry.of(entry.getKey(), Booleans.DEFAULT_MISSING_VALUE);
        }
        return ImmutableBooleanHistoricalEntry.of(entry.getKey(), boxedValue.booleanValue());
    }

    static IBooleanEntry valueOf(final FDate key, final boolean value) {
        return ImmutableBooleanHistoricalEntry.of(key, value);
    }

    static IBooleanEntry valueOfNotNullSafe(final FDate key, final boolean value) {
        return ImmutableBooleanHistoricalEntry.of(key, value);
    }

    static IBooleanEntry valueOf(final IEvaluateGenericKey<FDate> timeConverter, final long index,
            final boolean value) {
        return ImmutableBooleanHistoricalEntry.of(timeConverter.evaluateGeneric(index), value);
    }

    static IBooleanEntry valueOfNotNullSafe(final IEvaluateGenericKey<FDate> timeConverter, final long index,
            final boolean value) {
        return ImmutableBooleanHistoricalEntry.of(timeConverter.evaluateGeneric(index), value);
    }

    static boolean unwrapEntryValue(final IBooleanEntry entry) {
        if (entry == null) {
            return Booleans.DEFAULT_MISSING_VALUE;
        } else {
            return entry.getValue();
        }
    }

    static FDate unwrapEntryKey(final IBooleanEntry entry) {
        if (entry == null) {
            return null;
        } else {
            return entry.getKey();
        }
    }

}
