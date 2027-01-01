package de.invesdwin.util.collections.loadingcache.historical.primitive.integers;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.math.Integers;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.IFDateProvider;

@Immutable
public final class ImmutableIntegerHistoricalEntry implements IIntegerEntry {

    private final FDate key;
    private final int value;

    private ImmutableIntegerHistoricalEntry(final FDate key, final int value) {
        this.key = key;
        this.value = value;
    }

    public static ImmutableIntegerHistoricalEntry of(final IFDateProvider key, final int value) {
        return new ImmutableIntegerHistoricalEntry(key.asFDate(), value);
    }

    public static ImmutableIntegerHistoricalEntry ofMissing(final IFDateProvider key) {
        return of(key, Integers.DEFAULT_MISSING_VALUE);
    }

    @Override
    public FDate getKey() {
        return key;
    }

    @Override
    public int getValue() {
        return value;
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(key, Integer.valueOf(getValue()));
    }

    @Override
    public boolean equals(final Object obj) {
        if (obj instanceof IIntegerEntry) {
            final IIntegerEntry cObj = (IIntegerEntry) obj;
            return Objects.equals(key, cObj.getKey()) && getValue() == cObj.getValue();
        }
        return false;
    }

    @Override
    public String toString() {
        return key + " -> " + Integer.toString(getValue());
    }

}
