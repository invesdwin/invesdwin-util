package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.math.Booleans;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.IFDateProvider;

@Immutable
public final class ImmutableBooleanHistoricalEntry implements IBooleanEntry {

    private final FDate key;
    private final boolean value;

    private ImmutableBooleanHistoricalEntry(final FDate key, final boolean value) {
        this.key = key;
        this.value = value;
    }

    public static ImmutableBooleanHistoricalEntry of(final IFDateProvider key, final boolean value) {
        return new ImmutableBooleanHistoricalEntry(key.asFDate(), value);
    }

    public static ImmutableBooleanHistoricalEntry ofMissing(final IFDateProvider key) {
        return of(key, Booleans.DEFAULT_MISSING_VALUE);
    }

    @Override
    public FDate getKey() {
        return key;
    }

    @Override
    public boolean getValue() {
        return value;
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(key, Boolean.valueOf(getValue()));
    }

    @Override
    public boolean equals(final Object obj) {
        if (obj instanceof IBooleanEntry) {
            final IBooleanEntry cObj = (IBooleanEntry) obj;
            return Objects.equals(key, cObj.getKey()) && getValue() == cObj.getValue();
        }
        return false;
    }

    @Override
    public String toString() {
        return key + " -> " + Boolean.toString(getValue());
    }

}
