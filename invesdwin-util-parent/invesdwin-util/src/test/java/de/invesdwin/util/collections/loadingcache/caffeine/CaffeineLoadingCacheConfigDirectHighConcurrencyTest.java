package de.invesdwin.util.collections.loadingcache.caffeine;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.loadingcache.ALoadingCache;

@NotThreadSafe
public class CaffeineLoadingCacheConfigDirectHighConcurrencyTest {

    @Test
    public void highConcurrencyConfigSupportsThreadSafetyFalse() {
        final ACaffeineLoadingCacheConfig<String, Integer> config = new ACaffeineLoadingCacheConfig<String, Integer>() {
            @Override
            protected Integer loadValue(final String key) {
                return 1;
            }
        };
        config.setThreadSafeOverride(false);
        final ALoadingCache<String, Integer> cache = config.newInstance();
        Assertions.assertThat(cache.get("probe")).isEqualTo(1);
    }

}
