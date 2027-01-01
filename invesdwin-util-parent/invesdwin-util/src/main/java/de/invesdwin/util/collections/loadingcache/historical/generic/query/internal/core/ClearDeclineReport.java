package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core;

import java.util.concurrent.atomic.AtomicLong;

import javax.annotation.concurrent.ThreadSafe;

import org.slf4j.helpers.Reporter;

import de.invesdwin.util.time.date.millis.FDateMillis;
import de.invesdwin.util.time.duration.Duration;

/**
 * Reports a historical-cache {@code clear()} that was refused, for the two query cores that share this shape
 * ({@link CachedGenericHistoricalCacheQueryCore#clear()} and {@link TrailingGenericHistoricalCacheQueryCore#clear()}): both ask
 * {@code cachedQueryActiveLock} with a zero-wait tryLock and, on refusal, simply do nothing - so the cache keeps the
 * values a caller just asked to drop.
 * <p>
 * Why a counter instead of a line per decline: {@code clear()} sits on cache-maintenance paths that can be called
 * repeatedly while a query window is being walked elsewhere, and an unbounded warn there is a log storm that buries the
 * very signal it adds. The counter says how often, and the rate-limited warn (once a minute for the whole JVM) says
 * that it is happening at all. The first decline is always reported.
 */
@ThreadSafe
final class ClearDeclineReport {

    private static final AtomicLong DECLINES = new AtomicLong();
    private static final AtomicLong LAST_WARN_MILLIS = new AtomicLong();

    private ClearDeclineReport() {
        //statics only
    }

    static void declined(final String coreName) {
        final long count = DECLINES.incrementAndGet();
        final String what = "Historical-cache clear() declined " + count + " time(s): " + coreName
                + " could not take its active-query lock, so the cached values stay in memory";
        if (count == 1L) {
            //the first one is the one that tells you this is happening at all
            Reporter.warn(what);
            LAST_WARN_MILLIS.set(FDateMillis.nowMillis());
        } else {
            final long last = LAST_WARN_MILLIS.get();
            if (Duration.ONE_MINUTE.isLessThanMillis(FDateMillis.nowMillis() - last)
                    && LAST_WARN_MILLIS.compareAndSet(last, FDateMillis.nowMillis())) {
                Reporter.warn(what);
            } else {
                Reporter.debug(what);
            }
        }
    }
}
