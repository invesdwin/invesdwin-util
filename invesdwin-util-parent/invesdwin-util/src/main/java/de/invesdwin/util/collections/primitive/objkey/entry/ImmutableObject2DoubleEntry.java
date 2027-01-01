package de.invesdwin.util.collections.primitive.objkey.entry;

import java.util.Map;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.bean.AValueObject;
import de.invesdwin.util.lang.Objects;
import it.unimi.dsi.fastutil.objects.Object2DoubleMap;

@Immutable
public class ImmutableObject2DoubleEntry<K> extends AValueObject implements Object2DoubleMap.Entry<K> {

    private final K key;
    private final double value;

    protected ImmutableObject2DoubleEntry(final K key, final double value) {
        this.key = key;
        this.value = value;
    }

    public static <K> ImmutableObject2DoubleEntry<K> of(final K key, final double value) {
        return new ImmutableObject2DoubleEntry<K>(key, value);
    }

    @Override
    public K getKey() {
        return key;
    }

    @Override
    public double getDoubleValue() {
        return value;
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(getKey(), getDoubleValue());
    }

    @Override
    public boolean equals(final Object obj) {
        if (obj instanceof Object2DoubleMap.Entry) {
            @SuppressWarnings("rawtypes")
            final Object2DoubleMap.Entry castObj = (Object2DoubleMap.Entry) obj;
            return Objects.equals(getKey(), castObj.getKey()) && Objects.equals(getDoubleValue(), castObj.getDoubleValue());
        } else if (obj instanceof Map.Entry) {
            @SuppressWarnings("rawtypes")
            final Map.Entry castObj = (Map.Entry) obj;
            return Objects.equals(getKey(), castObj.getKey()) && Objects.equals(getDoubleValue(), castObj.getValue());
        } else {
            return false;
        }
    }

    @Override
    public double setValue(final double value) {
        throw new UnsupportedOperationException();
    }

}
