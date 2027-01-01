package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.math.Booleans;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.IFDateProvider;

@Immutable
public final class ImmutableBooleanHistoricalEntry implements IBooleanHistoricalEntry {

    private final FDate key;
    private final boolean present;
    private final boolean value;

    private ImmutableBooleanHistoricalEntry(final FDate key, final boolean present, final boolean value) {
        this.key = key;
        this.present = present;
        this.value = value;
    }

    public static ImmutableBooleanHistoricalEntry of(final IFDateProvider key, final boolean value) {
        return new ImmutableBooleanHistoricalEntry(key.asFDate(), true, value);
    }

    public static ImmutableBooleanHistoricalEntry ofLoadedNull(final IFDateProvider key) {
        return new ImmutableBooleanHistoricalEntry(key.asFDate(), false, Booleans.DEFAULT_MISSING_VALUE);
    }

    public static ImmutableBooleanHistoricalEntry ofNullable(final IFDateProvider key, final Boolean value) {
        if (value == null) {
            return ofLoadedNull(key);
        } else {
            return of(key, value.booleanValue());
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
    public boolean getBooleanValue() {
        if (present) {
            return value;
        } else {
            return Booleans.DEFAULT_MISSING_VALUE;
        }
    }

    @Override
    public boolean getBooleanValueIfPresent() {
        return getBooleanValue();
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(key, Boolean.valueOf(present), Boolean.valueOf(present ? value : Booleans.DEFAULT_MISSING_VALUE));
    }

    @Override
    public boolean equals(final Object obj) {
        if (obj instanceof IBooleanHistoricalEntry) {
            final IBooleanHistoricalEntry cObj = (IBooleanHistoricalEntry) obj;
            return Objects.equals(key, cObj.getKey()) && present == cObj.isValuePresent()
                    && (!present || value == cObj.getBooleanValue());
        }
        return false;
    }

    @Override
    public String toString() {
        return key + " -> " + (present ? Boolean.toString(value) : "null");
    }

}
