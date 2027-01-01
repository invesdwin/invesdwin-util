package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles;

import de.invesdwin.util.collections.loadingcache.historical.generic.ImmutableGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.time.date.FDate;

public interface IDoubleHistoricalEntry {

    FDate getKey();

    /**
     * True once the payload or the loaded-null state is known. Immutable typed entries are always loaded.
     */
    boolean isLoaded();

    /**
     * True only for a legal present payload; loaded-null, zero and NaN are never inferred from the numeric value.
     */
    boolean isValuePresent();

    /**
     * Primitive scalar boundary: loaded-null and unloaded entries surface as NaN. Presence stays exact via the flags.
     */
    double getDoubleValue();

    /**
     * Primitive scalar boundary without triggering a lazy load; absent or loaded-null surfaces as NaN.
     */
    double getDoubleValueIfPresent();

    default IGenericHistoricalEntry<Double> asBoxedEntry() {
        if (isValuePresent()) {
            return ImmutableGenericHistoricalEntry.of(getKey(), Double.valueOf(getDoubleValue()));
        } else {
            return ImmutableGenericHistoricalEntry.of(getKey(), null);
        }
    }

}
