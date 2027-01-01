package de.invesdwin.util.collections.loadingcache.historical.primitive.integers;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.math.Integers;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.IFDateProvider;

@Immutable
public final class ImmutableIntegerHistoricalEntry implements IIntegerHistoricalEntry {

    private final FDate key;
    private final boolean present;
    private final int value;

    private ImmutableIntegerHistoricalEntry(final FDate key, final boolean present, final int value) {
        this.key = key;
        this.present = present;
        this.value = value;
    }

    public static ImmutableIntegerHistoricalEntry of(final IFDateProvider key, final int value) {
        return new ImmutableIntegerHistoricalEntry(key.asFDate(), true, value);
    }

    public static ImmutableIntegerHistoricalEntry ofLoadedNull(final IFDateProvider key) {
        return new ImmutableIntegerHistoricalEntry(key.asFDate(), false, Integers.DEFAULT_MISSING_VALUE);
    }

    public static ImmutableIntegerHistoricalEntry ofNullable(final IFDateProvider key, final Integer value) {
        if (value == null) {
            return ofLoadedNull(key);
        } else {
            return of(key, value.intValue());
        }
    }

    @Override
    public FDate getKey() {
        return key;
    }

    @Override
    public boolean isLoaded() {
        return true;
    }

    @Override
    public boolean isValuePresent() {
        return present;
    }

    @Override
    public int getIntegerValue() {
        if (present) {
            return value;
        } else {
            return Integers.DEFAULT_MISSING_VALUE;
        }
    }

    @Override
    public int getIntegerValueIfPresent() {
        return getIntegerValue();
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(key, Boolean.valueOf(present), Integer.valueOf(present ? value : Integers.DEFAULT_MISSING_VALUE));
    }

    @Override
    public boolean equals(final Object obj) {
        if (obj instanceof IIntegerHistoricalEntry) {
            final IIntegerHistoricalEntry cObj = (IIntegerHistoricalEntry) obj;
            return Objects.equals(key, cObj.getKey()) && present == cObj.isValuePresent()
                    && (!present || value == cObj.getIntegerValue());
        }
        return false;
    }

    @Override
    public String toString() {
        return key + " -> " + (present ? Integer.toString(value) : "null");
    }

}
