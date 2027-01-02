package de.invesdwin.util.collections.primitive.objkey.entry;

import java.util.Map;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.bean.AValueObject;
import de.invesdwin.util.lang.Objects;
import it.unimi.dsi.fastutil.objects.Object2BooleanMap;

@Immutable
public class ImmutableObject2BooleanEntry<K> extends AValueObject implements Object2BooleanMap.Entry<K> {

    private final K key;
    private final boolean value;

    protected ImmutableObject2BooleanEntry(final K key, final boolean value) {
        this.key = key;
        this.value = value;
    }

    public static <K> ImmutableObject2BooleanEntry<K> of(final K key, final boolean value) {
        return new ImmutableObject2BooleanEntry<K>(key, value);
    }

    @Override
    public K getKey() {
        return key;
    }

    @Override
    public boolean getBooleanValue() {
        return value;
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(getKey(), getBooleanValue());
    }

    @Override
    public boolean equals(final Object obj) {
        if (obj instanceof Object2BooleanMap.Entry) {
            @SuppressWarnings("rawtypes")
            final Object2BooleanMap.Entry castObj = (Object2BooleanMap.Entry) obj;
            return Objects.equals(getKey(), castObj.getKey()) && Objects.equals(getBooleanValue(), castObj.getBooleanValue());
        } else if (obj instanceof Map.Entry) {
            @SuppressWarnings("rawtypes")
            final Map.Entry castObj = (Map.Entry) obj;
            return Objects.equals(getKey(), castObj.getKey()) && Objects.equals(getBooleanValue(), castObj.getValue());
        } else {
            return false;
        }
    }

    @Override
    public boolean setValue(final boolean value) {
        throw new UnsupportedOperationException();
    }

}
