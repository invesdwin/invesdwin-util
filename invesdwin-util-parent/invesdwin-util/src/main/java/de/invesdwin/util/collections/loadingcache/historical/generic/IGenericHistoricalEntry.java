package de.invesdwin.util.collections.loadingcache.historical.generic;

import java.util.Map.Entry;

import de.invesdwin.util.collections.iterable.ATransformingIterable;
import de.invesdwin.util.collections.iterable.ATransformingIterator;
import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.iterable.skip.ASkippingIterable;
import de.invesdwin.util.collections.iterable.skip.ASkippingIterator;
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

    static <V> ICloseableIterable<FDate> unwrapEntryKeys(final ICloseableIterable<IGenericHistoricalEntry<V>> entries) {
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

    static <V> ICloseableIterable<V> unwrapEntryValues(final ICloseableIterable<IGenericHistoricalEntry<V>> entries) {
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

    static <V> ICloseableIterator<FDate> unwrapEntryKeys(final ICloseableIterator<IGenericHistoricalEntry<V>> entries) {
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

    static <V> ICloseableIterator<V> unwrapEntryValues(final ICloseableIterator<IGenericHistoricalEntry<V>> entries) {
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

    static <V> ICloseableIterator<IGenericHistoricalEntry<V>> skipEmpty(
            final ICloseableIterator<IGenericHistoricalEntry<V>> entries) {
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

    static <V> ICloseableIterable<IGenericHistoricalEntry<V>> skipEmpty(
            final ICloseableIterable<IGenericHistoricalEntry<V>> entries) {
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
