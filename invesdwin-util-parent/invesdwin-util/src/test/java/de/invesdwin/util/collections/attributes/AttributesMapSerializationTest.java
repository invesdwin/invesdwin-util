package de.invesdwin.util.collections.attributes;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.delegate.ADelegateMap;
import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.marshallers.serde.RemoteFastSerializingSerde;

@NotThreadSafe
public class AttributesMapSerializationTest {

    @Test
    public void clonedAttributesPreserveEntriesAndDelegateMode() {
        assertClone(new AttributesMap(), false);
        assertClone(new AttributesMap(ILockCollectionFactory.getInstance(true, false)), false);
        assertClone(new AttributesMap(ILockCollectionFactory.getInstance(false, false)), false);
        assertClone(new AttributesMap(ILockCollectionFactory.getInstance(true, true)), false);
    }

    @Test
    public void clonedAttributesPreserveEntriesAndDelegateModeThroughFst() {
        assertClone(new AttributesMap(), true);
        assertClone(new AttributesMap(ILockCollectionFactory.getInstance(true, false)), true);
        assertClone(new AttributesMap(ILockCollectionFactory.getInstance(false, false)), true);
        assertClone(new AttributesMap(ILockCollectionFactory.getInstance(true, true)), true);
    }

    private static void assertClone(final AttributesMap original, final boolean fst) {
        original.put("number", 42);
        original.put("text", "value");
        final AttributesMap clone = fst ? RemoteFastSerializingSerde.<AttributesMap> get().deepClone(original)
                : Objects.deepClone(original);
        Assertions.assertThat(clone).isNotSameAs(original);
        Assertions.assertThat(clone.getClass()).isEqualTo(original.getClass());
        Assertions.assertThat(delegateClassName(clone)).isEqualTo(delegateClassName(original));
        Assertions.assertThat(clone.get("number")).isEqualTo(42);
        Assertions.assertThat(clone.get("text")).isEqualTo("value");
        clone.put("text", "clone");
        Assertions.assertThat(original.get("text")).isEqualTo("value");
    }

    private static String delegateClassName(final AttributesMap map) {
        return ADelegateMap.maybeUnwrapToRoot(map).getClass().getSimpleName();
    }

}
