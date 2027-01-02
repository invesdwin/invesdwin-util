package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles;

import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.IPrimitiveHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalValue;
import de.invesdwin.util.collections.loadingcache.historical.generic.ImmutableGenericHistoricalEntry;
import de.invesdwin.util.math.Doubles;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericKey;
import de.invesdwin.util.time.date.FDate;

public interface IDoubleEntry extends IGenericHistoricalValue<Double>, IPrimitiveHistoricalEntry {

    FDate getKey();

    double getValue();

    default boolean isLoaded() {
        return true;
    }

    default boolean isValueNaN() {
        return Doubles.isNaN(getValueIfPresent());
    }

    /**
     * Presence is derived from the missing-value sentinel: NaN is absent, every other primitive is present.
     */
    default boolean isValuePresent() {
        return !isValueNaN();
    }

    /**
     * Scalar boundary helper without forcing a lazy load; an unloaded entry is absent and surfaces as NaN.
     */
    default double getValueIfPresent() {
        return getValue();
    }

    default IGenericHistoricalEntry<Double> asBoxedEntry() {
        if (isValuePresent()) {
            return ImmutableGenericHistoricalEntry.of(getKey(), Double.valueOf(getValue()));
        } else {
            return ImmutableGenericHistoricalEntry.of(getKey(), null);
        }
    }

    @Override
    default IGenericHistoricalEntry<Double> asHistoricalEntry() {
        return asBoxedEntry();
    }

    static IDoubleEntry fromBoxed(final IGenericHistoricalEntry<Double> entry) {
        if (entry == null || entry.getKey() == null) {
            return null;
        }
        final Double boxedValue = entry.getValue();
        if (boxedValue == null) {
            return ImmutableDoubleHistoricalEntry.of(entry.getKey(), Doubles.NaN);
        }
        return ImmutableDoubleHistoricalEntry.of(entry.getKey(), boxedValue.doubleValue());
    }

    static IDoubleEntry valueOf(final FDate key, final double value) {
        if (Doubles.isNaN(value)) {
            return null;
        } else {
            return ImmutableDoubleHistoricalEntry.of(key, value);
        }
    }

    static IDoubleEntry valueOfNotNullSafe(final FDate key, final double value) {
        return ImmutableDoubleHistoricalEntry.of(key, value);
    }

    static IDoubleEntry valueOf(final IEvaluateGenericKey<FDate> timeConverter, final long index, final double value) {
        if (Doubles.isNaN(value)) {
            return null;
        } else {
            return ImmutableDoubleHistoricalEntry.of(timeConverter.evaluateGeneric(index), value);
        }
    }

    static IDoubleEntry valueOfNotNullSafe(final IEvaluateGenericKey<FDate> timeConverter, final long index,
            final double value) {
        return ImmutableDoubleHistoricalEntry.of(timeConverter.evaluateGeneric(index), value);
    }

    static double unwrapEntryValue(final IDoubleEntry entry) {
        if (entry == null) {
            return Doubles.NaN;
        } else {
            return entry.getValue();
        }
    }

    static FDate unwrapEntryKey(final IDoubleEntry entry) {
        if (entry == null) {
            return null;
        } else {
            return entry.getKey();
        }
    }

}
