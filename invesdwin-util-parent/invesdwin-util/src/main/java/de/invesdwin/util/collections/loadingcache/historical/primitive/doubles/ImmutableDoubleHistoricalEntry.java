package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.IFDateProvider;

@Immutable
public final class ImmutableDoubleHistoricalEntry implements IDoubleHistoricalEntry {

    private final FDate key;
    private final boolean present;
    private final double value;

    private ImmutableDoubleHistoricalEntry(final FDate key, final boolean present, final double value) {
        this.key = key;
        this.present = present;
        this.value = value;
    }

    public static ImmutableDoubleHistoricalEntry of(final IFDateProvider key, final double value) {
        return new ImmutableDoubleHistoricalEntry(key.asFDate(), true, value);
    }

    public static ImmutableDoubleHistoricalEntry ofLoadedNull(final IFDateProvider key) {
        return new ImmutableDoubleHistoricalEntry(key.asFDate(), false, Double.NaN);
    }

    public static ImmutableDoubleHistoricalEntry ofNullable(final IFDateProvider key, final Double value) {
        if (value == null) {
            return ofLoadedNull(key);
        } else {
            return of(key, value.doubleValue());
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
    public double getDoubleValue() {
        if (present) {
            return value;
        } else {
            return Double.NaN;
        }
    }

    @Override
    public double getDoubleValueIfPresent() {
        return getDoubleValue();
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(key, Boolean.valueOf(present), Double.valueOf(present ? value : Double.NaN));
    }

    @Override
    public boolean equals(final Object obj) {
        if (obj instanceof IDoubleHistoricalEntry) {
            final IDoubleHistoricalEntry cObj = (IDoubleHistoricalEntry) obj;
            return Objects.equals(key, cObj.getKey()) && present == cObj.isValuePresent()
                    && (!present || Objects.equals(value, cObj.getDoubleValue()));
        }
        return false;
    }

    @Override
    public String toString() {
        return key + " -> " + (present ? Double.toString(value) : "null");
    }

}
