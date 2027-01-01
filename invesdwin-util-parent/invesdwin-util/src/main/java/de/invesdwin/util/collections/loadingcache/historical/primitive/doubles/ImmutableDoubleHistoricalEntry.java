package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.math.Doubles;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.IFDateProvider;

@Immutable
public final class ImmutableDoubleHistoricalEntry implements IDoubleEntry {

    private final FDate key;
    private final double value;

    private ImmutableDoubleHistoricalEntry(final FDate key, final double value) {
        this.key = key;
        this.value = value;
    }

    public static ImmutableDoubleHistoricalEntry of(final IFDateProvider key, final double value) {
        return new ImmutableDoubleHistoricalEntry(key.asFDate(), value);
    }

    public static ImmutableDoubleHistoricalEntry ofMissing(final IFDateProvider key) {
        return of(key, Double.NaN);
    }

    @Override
    public FDate getKey() {
        return key;
    }

    @Override
    public double getValue() {
        return value;
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(key, Double.valueOf(getValue()));
    }

    @Override
    public boolean equals(final Object obj) {
        if (obj instanceof IDoubleEntry) {
            final IDoubleEntry cObj = (IDoubleEntry) obj;
            return Objects.equals(key, cObj.getKey()) && Double.compare(getValue(), cObj.getValue()) == 0;
        }
        return false;
    }

    @Override
    public String toString() {
        return key + " -> " + Double.toString(getValue());
    }

}
