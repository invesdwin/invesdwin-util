package de.invesdwin.util.collections.loadingcache.historical.primitive.integers;

import de.invesdwin.util.collections.loadingcache.historical.generic.ImmutableGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.time.date.FDate;

public interface IIntegerHistoricalEntry {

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
    int getIntegerValue();

    /**
     * Primitive scalar boundary without triggering a lazy load; absent or loaded-null surfaces as NaN.
     */
    int getIntegerValueIfPresent();

    default IGenericHistoricalEntry<Integer> asBoxedEntry() {
        if (isValuePresent()) {
            return ImmutableGenericHistoricalEntry.of(getKey(), Integer.valueOf(getIntegerValue()));
        } else {
            return ImmutableGenericHistoricalEntry.of(getKey(), null);
        }
    }

}
