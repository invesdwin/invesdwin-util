package de.invesdwin.util.collections.primitive.objkey.entry;

import java.util.Map;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.bean.AValueObject;
import de.invesdwin.util.lang.Objects;
import it.unimi.dsi.fastutil.objects.Object2IntMap;

@Immutable
public class ImmutableObject2IntEntry<K> extends AValueObject implements Object2IntMap.Entry<K> {

    private final K key;
    private final int value;

    protected ImmutableObject2IntEntry(final K key, final int value) {
        this.key = key;
        this.value = value;
    }

    public static <K> ImmutableObject2IntEntry<K> of(final K key, final int value) {
        return new ImmutableObject2IntEntry<K>(key, value);
    }

    @Override
    public K getKey() {
        return key;
    }

    @Override
    public int getIntValue() {
        return value;
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(getKey(), getIntValue());
    }

    @Override
    public boolean equals(final Object obj) {
        if (obj instanceof Object2IntMap.Entry) {
            @SuppressWarnings("rawtypes")
            final Object2IntMap.Entry castObj = (Object2IntMap.Entry) obj;
            return Objects.equals(getKey(), castObj.getKey()) && Objects.equals(getIntValue(), castObj.getIntValue());
        } else if (obj instanceof Map.Entry) {
            @SuppressWarnings("rawtypes")
            final Map.Entry castObj = (Map.Entry) obj;
            return Objects.equals(getKey(), castObj.getKey()) && Objects.equals(getIntValue(), castObj.getValue());
        } else {
            return false;
        }
    }

    @Override
    public int setValue(final int value) {
        throw new UnsupportedOperationException();
    }

}
