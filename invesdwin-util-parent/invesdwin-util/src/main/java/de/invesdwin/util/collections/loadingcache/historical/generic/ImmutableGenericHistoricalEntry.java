package de.invesdwin.util.collections.loadingcache.historical.generic;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.IFDateProvider;

@Immutable
public final class ImmutableGenericHistoricalEntry<T> implements IGenericHistoricalEntry<T> {
    private final FDate key;
    private final T value;

    private ImmutableGenericHistoricalEntry(final FDate key, final T value) {
        this.key = key;
        this.value = value;
    }

    @Override
    public boolean isValuePresent() {
        return value != null;
    }

    @Override
    public FDate getKey() {
        return key;
    }

    @Override
    public T getValue() {
        return value;
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(IGenericHistoricalEntry.class, getValue());
    }

    @Override
    public boolean equals(final Object obj) {
        if (obj instanceof IGenericHistoricalEntry) {
            final IGenericHistoricalEntry<?> cObj = (IGenericHistoricalEntry<?>) obj;
            return Objects.equals(getValue(), cObj.getValue());
        }
        return false;
    }

    public static <T> IGenericHistoricalEntry<T> of(final IFDateProvider key, final T value) {
        return new ImmutableGenericHistoricalEntry<T>(key.asFDate(), value);
    }

    @SuppressWarnings("unchecked")
    public static <T> IGenericHistoricalEntry<T> maybeExtractKey(final AGenericHistoricalCache<T> parent, final IFDateProvider key,
            final T value) {
        if (value == null) {
            //null entries are valid and we still need to be able to query further back in time
            return ImmutableGenericHistoricalEntry.of(key, null);
        } else if (value instanceof IGenericHistoricalEntry) {
            return (IGenericHistoricalEntry<T>) value;
        } else if (value instanceof FDate) {
            return ImmutableGenericHistoricalEntry.of((FDate) value, value);
        } else if (value instanceof IGenericHistoricalValue) {
            final IGenericHistoricalValue<T> cValue = (IGenericHistoricalValue<T>) value;
            return (IGenericHistoricalEntry<T>) cValue.asHistoricalEntry();
        } else {
            final FDate valueKey = parent.extractKey(key, value);
            return ImmutableGenericHistoricalEntry.of(valueKey, value);
        }
    }

    @Override
    public String toString() {
        return getKey() + " -> " + getValue();
    }

}