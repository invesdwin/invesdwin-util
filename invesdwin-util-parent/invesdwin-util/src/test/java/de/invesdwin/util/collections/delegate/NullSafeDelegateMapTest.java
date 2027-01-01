package de.invesdwin.util.collections.delegate;

import java.util.Map;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.Collections;
import de.invesdwin.util.collections.factory.ILockCollectionFactory;

@NotThreadSafe
public class NullSafeDelegateMapTest {

    @Test
    public void nullPutAndPutIfAbsentRemoveInsteadOfReachingConcurrentDelegate() {
        final Map<String, String> delegate = ILockCollectionFactory.getInstance(true).newConcurrentMap();
        final NullSafeDelegateMap<String, String> map = new NullSafeDelegateMap<>(delegate);
        map.put("value", "first");
        Assertions.assertThat(map.put("value", null)).isEqualTo("first");
        Assertions.assertThat(map.containsKey("value")).isFalse();
        map.put("existing", "present");
        Assertions.assertThat(map.putIfAbsent("existing", null)).isEqualTo("present");
        Assertions.assertThat(map.containsKey("existing")).isFalse();
        Assertions.assertThat(map.putIfAbsent("absent", null)).isNull();
        Assertions.assertThat(map.containsKey("absent")).isFalse();
    }

    @Test
    public void putAllRemovesNullValueEntries() {
        final Map<String, String> delegate = ILockCollectionFactory.getInstance(true).newConcurrentMap();
        final NullSafeDelegateMap<String, String> map = new NullSafeDelegateMap<>(delegate);
        map.put("value", "first");
        map.putAll(Collections.singletonMap("value", null));
        Assertions.assertThat(map.containsKey("value")).isFalse();
        map.put("kept", "first");
        map.putAll(Collections.singletonMap("kept", "second"));
        Assertions.assertThat(map.get("kept")).isEqualTo("second");
    }

}
