package de.invesdwin.util.collections.loadingcache.historical.generic;

import java.util.Map.Entry;

import de.invesdwin.util.collections.iterable.ATransformingIterable;
import de.invesdwin.util.collections.iterable.ATransformingIterator;
import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.iterable.IGenericIterator;
import de.invesdwin.util.collections.iterable.skip.ASkippingIterable;
import de.invesdwin.util.collections.iterable.skip.ASkippingIterator;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericKey;
import de.invesdwin.util.time.date.FDate;

public interface IGenericHistoricalEntry<V> extends Entry<FDate, V> {

    @Deprecated
    @Override
    default V setValue(final V value) {
        throw new UnsupportedOperationException();
    }

    default boolean isValuePresent() {
        return true;
    }

    default V getValueIfPresent() {
        return getValue();
    }

    @SuppressWarnings("unchecked")
    static <V> IGenericHistoricalEntry<V> valueOf(final IGenericHistoricalEntry<V> entry) {
        return entry;
    }

    static <V> IGenericHistoricalEntry<V> valueOf(final FDate key, final V value) {
        if (value == null) {
            return null;
        } else {
            return valueOfNotNullSafe(key, value);
        }
    }

    @SuppressWarnings("unchecked")
    static <V> IGenericHistoricalEntry<V> valueOfNotNullSafe(final FDate key, final V value) {
        if (value instanceof IGenericHistoricalEntry) {
            return (IGenericHistoricalEntry<V>) value;
        } else {
            return ImmutableGenericHistoricalEntry.of(key, value);
        }
    }

    static <V> IGenericHistoricalEntry<V> valueOf(final IEvaluateGenericKey<FDate> timeConverter, final long index,
            final V value) {
        if (value == null) {
            return null;
        } else {
            return valueOfNotNullSafe(timeConverter, index, value);
        }
    }

    static <V> IGenericHistoricalEntry<V> valueOfNotNullSafe(final IEvaluateGenericKey<FDate> timeConverter, final long index,
            final V value) {
        return ImmutableGenericHistoricalEntry.of(timeConverter.evaluateGeneric(index), value);
    }

    static <T> IGenericHistoricalEntry<T> valueOf(final IGenericHistoricalValue<?> value) {
        if (value == null) {
            return null;
        } else {
            return (IGenericHistoricalEntry<T>) value.asHistoricalEntry();
        }
    }

    static <V> V unwrapEntryValue(final IGenericHistoricalEntry<V> entry) {
        if (entry == null) {
            return null;
        } else {
            return entry.getValue();
        }
    }

    static <V> IGenericIterable<FDate> unwrapEntryKeys(final IGenericIterable<IGenericHistoricalEntry<V>> entries) {
        if (entries == null) {
            return null;
        } else {
            return new ATransformingIterable<IGenericHistoricalEntry<V>, FDate>(entries) {
                @Override
                protected FDate transform(final IGenericHistoricalEntry<V> value) {
                    return value.getKey();
                }
            };
        }
    }

    static <V> IGenericIterable<V> unwrapEntryValues(final IGenericIterable<IGenericHistoricalEntry<V>> entries) {
        if (entries == null) {
            return null;
        } else {
            return new ATransformingIterable<IGenericHistoricalEntry<V>, V>(entries) {
                @Override
                protected V transform(final IGenericHistoricalEntry<V> value) {
                    return value.getValue();
                }
            };
        }
    }

    static <V> IGenericIterator<FDate> unwrapEntryKeys(final IGenericIterator<IGenericHistoricalEntry<V>> entries) {
        if (entries == null) {
            return null;
        } else {
            return new ATransformingIterator<IGenericHistoricalEntry<V>, FDate>(entries) {
                @Override
                protected FDate transform(final IGenericHistoricalEntry<V> value) {
                    return value.getKey();
                }
            };
        }
    }

    static <V> IGenericIterator<V> unwrapEntryValues(final IGenericIterator<IGenericHistoricalEntry<V>> entries) {
        if (entries == null) {
            return null;
        } else {
            return new ATransformingIterator<IGenericHistoricalEntry<V>, V>(entries) {
                @Override
                protected V transform(final IGenericHistoricalEntry<V> value) {
                    return value.getValue();
                }
            };
        }
    }

    static <V> FDate unwrapEntryKey(final IGenericHistoricalEntry<V> entry) {
        if (entry == null) {
            return null;
        } else {
            return entry.getKey(); //internalAssertValue already has made sure that the entry key is the valueKey
        }
    }

    static <V> IGenericIterator<IGenericHistoricalEntry<V>> skipEmpty(
            final IGenericIterator<IGenericHistoricalEntry<V>> entries) {
        if (entries == null) {
            return null;
        } else {
            return new ASkippingIterator<IGenericHistoricalEntry<V>>(entries) {
                @Override
                protected boolean skip(final IGenericHistoricalEntry<V> element) {
                    //explicitly load value
                    return element.getValue() == null;
                }
            };
        }
    }

    static <V> IGenericIterable<IGenericHistoricalEntry<V>> skipEmpty(
            final IGenericIterable<IGenericHistoricalEntry<V>> entries) {
        if (entries == null) {
            return null;
        } else {
            return new ASkippingIterable<IGenericHistoricalEntry<V>>(entries) {
                @Override
                protected boolean skip(final IGenericHistoricalEntry<V> element) {
                    //explicitly load value
                    return element.getValue() == null;
                }
            };
        }
    }

}
