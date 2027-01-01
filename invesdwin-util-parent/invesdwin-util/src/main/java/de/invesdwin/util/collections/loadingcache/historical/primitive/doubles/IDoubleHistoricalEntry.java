package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles;

import de.invesdwin.util.collections.loadingcache.historical.ImmutableHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.IHistoricalEntry;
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

    default IHistoricalEntry<Double> asBoxedEntry() {
        if (isValuePresent()) {
            return ImmutableHistoricalEntry.of(getKey(), Double.valueOf(getDoubleValue()));
        } else {
            return ImmutableHistoricalEntry.of(getKey(), null);
        }
    }

}
