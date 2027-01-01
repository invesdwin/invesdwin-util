package de.invesdwin.util.collections.loadingcache.historical.primitive;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.loadingcache.historical.generic.AGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.ABooleanHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.ADoubleHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.AIntegerHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerHistoricalEntry;
import de.invesdwin.util.math.expression.lambda.IEvaluateBooleanNullableFDate;
import de.invesdwin.util.math.expression.lambda.IEvaluateDoubleNullableFDate;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.math.expression.lambda.IEvaluateIntegerNullableFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDateBuilder;
import de.invesdwin.util.time.date.millis.FDateMillis;

@NotThreadSafe
public final class RetainedFootprintMain {

    private static final int SAMPLE_COUNT = 5;
    private static final long HANDSHAKE_TIMEOUT_MILLIS = 60000L;

    private RetainedFootprintMain() {}

    public static void main(final String[] args) throws Exception {
        if (args.length != 7) {
            throw new IllegalArgumentException(
                    "usage: <generic-double|typed-double|generic-integer|typed-integer|generic-boolean|typed-boolean> <present> <null> <lazy> <live-keyset> <ready-prefix> <metrics-out>");
        }
        final String arm = args[0];
        final int presentCount = Integer.parseInt(args[1]);
        final int nullCount = Integer.parseInt(args[2]);
        final int lazyCount = Integer.parseInt(args[3]);
        final int liveKeysetCount = Integer.parseInt(args[4]);
        final File readyPrefix = new File(args[5]);
        final File metricsOut = new File(args[6]);
        final int pid = currentPid();

        gcUntilStable();
        writeReady(readyPrefix, ".baseline", pid);
        awaitAck(readyPrefix, ".baseline.ack");
        final Object cache;
        if ("generic-double".equals(arm)) {
            cache = new GenericDoubleCache();
        } else if ("typed-double".equals(arm)) {
            cache = new TypedDoubleCache();
        } else if ("generic-integer".equals(arm)) {
            cache = new GenericIntegerCache();
        } else if ("typed-integer".equals(arm)) {
            cache = new TypedIntegerCache();
        } else if ("generic-boolean".equals(arm)) {
            cache = new GenericBooleanCache();
        } else if ("typed-boolean".equals(arm)) {
            cache = new TypedBooleanCache();
        } else {
            throw new IllegalArgumentException("unknown arm: " + arm);
        }

        final FDate base = FDateBuilder.newDate(2000, 1, 11);
        final int loadedPresent;
        if ("generic-double".equals(arm)) {
            loadedPresent = populateGenericDouble((GenericDoubleCache) cache, base, presentCount, nullCount, lazyCount);
        } else if ("typed-double".equals(arm)) {
            loadedPresent = populateTypedDouble((TypedDoubleCache) cache, base, presentCount, nullCount, lazyCount);
        } else if ("generic-integer".equals(arm)) {
            loadedPresent = populateGenericInteger((GenericIntegerCache) cache, base, presentCount, nullCount, lazyCount);
        } else if ("typed-integer".equals(arm)) {
            loadedPresent = populateTypedInteger((TypedIntegerCache) cache, base, presentCount, nullCount, lazyCount);
        } else if ("generic-boolean".equals(arm)) {
            loadedPresent = populateGenericBoolean((GenericBooleanCache) cache, base, presentCount, nullCount, lazyCount);
        } else {
            loadedPresent = populateTypedBoolean((TypedBooleanCache) cache, base, presentCount, nullCount, lazyCount);
        }
        if (loadedPresent != presentCount) {
            throw new IllegalStateException("loaded present count " + loadedPresent + " expected " + presentCount);
        }
        gcUntilStable();
        writeReady(readyPrefix, ".live", pid);
        awaitAck(readyPrefix, ".live.ack");

        final String metrics = collectMetrics(arm, cache, base, presentCount, nullCount, liveKeysetCount);
        writeBytes(metricsOut, metrics.getBytes(StandardCharsets.UTF_8));
    }

    private static int currentPid() {
        final String name = ManagementFactory.getRuntimeMXBean().getName();
        final int at = name.indexOf('@');
        return Integer.parseInt(at > 0 ? name.substring(0, at) : name);
    }

    private static File sibling(final File prefix, final String suffix) {
        return new File(prefix.getPath() + suffix);
    }

    private static void writeReady(final File prefix, final String suffix, final int pid) throws IOException {
        writeBytes(sibling(prefix, suffix), Integer.toString(pid).getBytes(StandardCharsets.UTF_8));
    }

    private static void writeBytes(final File file, final byte[] bytes) throws IOException {
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(bytes);
        }
    }

    private static void awaitAck(final File prefix, final String suffix) throws Exception {
        final File ack = sibling(prefix, suffix);
        final long deadline = FDateMillis.nowMillis() + HANDSHAKE_TIMEOUT_MILLIS;
        while (!ack.exists()) {
            if (FDateMillis.nowMillis() > deadline) {
                throw new IllegalStateException("handshake timeout waiting for " + ack);
            }
            Thread.sleep(25L);
        }
        if (!ack.delete()) {
            throw new IllegalStateException("ack delete failed: " + ack);
        }
    }

    private static void gcUntilStable() throws Exception {
        for (int i = 0; i < 4; i++) {
            System.gc();
            System.runFinalization();
            Thread.sleep(100L);
        }
        System.gc();
    }

    private static double doublePayload(final int idx) {
        switch (idx % 11) {
            case 0:
                return 0d;
            case 1:
                return -0d;
            case 2:
                return Double.NaN;
            default:
                return ((idx % 997) + 1) * 0.125d + idx * 0.000001d;
        }
    }

    private static int intPayload(final int idx) {
        switch (idx % 7) {
            case 0:
                return 0;
            case 1:
                return -7;
            case 2:
                return 13;
            default:
                return 1111 + idx * 997;
        }
    }

    private static boolean booleanPayload(final int idx) {
        return idx % 3 != 0;
    }

    private static int populateGenericDouble(final GenericDoubleCache cache, final FDate base, final int presentCount,
            final int nullCount, final int lazyCount) {
        for (int i = 0; i < presentCount; i++) {
            cache.query().getValue(base.addDays(i));
        }
        for (int i = 0; i < nullCount; i++) {
            cache.getShiftKeyProvider().put(base.addDays(presentCount + i), (Double) null);
        }
        for (int i = 0; i < lazyCount; i++) {
            cache.getShiftKeyProvider().put(base.addDays(presentCount + nullCount + i), (Double) null);
        }
        return cache.loads.get();
    }

    private static int populateTypedDouble(final TypedDoubleCache cache, final FDate base, final int presentCount,
            final int nullCount, final int lazyCount) {
        for (int i = 0; i < presentCount; i++) {
            cache.query().getValue(base.addDays(i));
        }
        for (int i = 0; i < nullCount; i++) {
            cache.putLoadedNullEntry(base.addDays(presentCount + i), false);
        }
        for (int i = 0; i < lazyCount; i++) {
            cache.getShiftKeyProvider().putEmpty(null, base.addDays(presentCount + nullCount + i), null, null);
        }
        return cache.loads.get();
    }

    private static int populateGenericInteger(final GenericIntegerCache cache, final FDate base, final int presentCount,
            final int nullCount, final int lazyCount) {
        for (int i = 0; i < presentCount; i++) {
            cache.query().getValue(base.addDays(i));
        }
        for (int i = 0; i < nullCount; i++) {
            cache.getShiftKeyProvider().put(base.addDays(presentCount + i), (Integer) null);
        }
        for (int i = 0; i < lazyCount; i++) {
            cache.getShiftKeyProvider().put(base.addDays(presentCount + nullCount + i), (Integer) null);
        }
        return cache.loads.get();
    }

    private static int populateTypedInteger(final TypedIntegerCache cache, final FDate base, final int presentCount,
            final int nullCount, final int lazyCount) {
        for (int i = 0; i < presentCount; i++) {
            cache.query().getValue(base.addDays(i));
        }
        for (int i = 0; i < nullCount; i++) {
            cache.putLoadedNullEntry(base.addDays(presentCount + i), false);
        }
        for (int i = 0; i < lazyCount; i++) {
            cache.getShiftKeyProvider().putEmpty(null, base.addDays(presentCount + nullCount + i), null, null);
        }
        return cache.loads.get();
    }

    private static int populateGenericBoolean(final GenericBooleanCache cache, final FDate base, final int presentCount,
            final int nullCount, final int lazyCount) {
        for (int i = 0; i < presentCount; i++) {
            cache.query().getValue(base.addDays(i));
        }
        for (int i = 0; i < nullCount; i++) {
            cache.getShiftKeyProvider().put(base.addDays(presentCount + i), (Boolean) null);
        }
        for (int i = 0; i < lazyCount; i++) {
            cache.getShiftKeyProvider().put(base.addDays(presentCount + nullCount + i), (Boolean) null);
        }
        return cache.loads.get();
    }

    private static int populateTypedBoolean(final TypedBooleanCache cache, final FDate base, final int presentCount,
            final int nullCount, final int lazyCount) {
        for (int i = 0; i < presentCount; i++) {
            cache.query().getValue(base.addDays(i));
        }
        for (int i = 0; i < nullCount; i++) {
            cache.putLoadedNullEntry(base.addDays(presentCount + i), false);
        }
        for (int i = 0; i < lazyCount; i++) {
            cache.getShiftKeyProvider().putEmpty(null, base.addDays(presentCount + nullCount + i), null, null);
        }
        return cache.loads.get();
    }

    //CHECKSTYLE:OFF benchmark metrics switch across typed and generic arms
    private static String collectMetrics(final String arm, final Object cache, final FDate base,
            final int presentCount, final int nullCount, final int liveKeysetCount) {
        final StringBuilder metrics = new StringBuilder();
        metrics.append("arm=").append(arm).append('\n');
        metrics.append("present_keys=").append(presentCount).append('\n');
        metrics.append("null_keys=").append(nullCount).append('\n');
        metrics.append("live_keyset_entries=").append(liveKeysetCount).append('\n');
        final FDate nullKey = base.addDays(presentCount);
        final FDate lazyKey = base.addDays(presentCount + nullCount);
        final int loads;
        final int size;
        final boolean presentPresent;
        final boolean presentLoaded;
        final boolean nullPresent;
        final boolean nullLoaded;
        final boolean lazyPresent;
        final boolean lazyLoaded;
        final String scalar;
        if (cache instanceof GenericDoubleCache) {
            final GenericDoubleCache c = (GenericDoubleCache) cache;
            loads = c.loads.get();
            size = c.size();
            final IGenericHistoricalEntry<Double> present = c.getEntryIfPresentUnadjusted(base);
            final IGenericHistoricalEntry<Double> nullEntry = c.getEntryIfPresentUnadjusted(nullKey);
            final IGenericHistoricalEntry<Double> lazyEntry = c.getEntryIfPresentUnadjusted(lazyKey);
            presentPresent = present != null && present.isValuePresent();
            presentLoaded = true;
            nullPresent = nullEntry != null && nullEntry.isValuePresent();
            nullLoaded = false;
            lazyPresent = lazyEntry != null && lazyEntry.isValuePresent();
            lazyLoaded = false;
            final Double value = c.query().getValue(base);
            scalar = "v0=" + Double.doubleToRawLongBits(value);
        } else if (cache instanceof TypedDoubleCache) {
            final TypedDoubleCache c = (TypedDoubleCache) cache;
            loads = c.loads.get();
            size = c.size();
            final IDoubleHistoricalEntry present = c.getEntryIfPresentUnadjusted(base);
            final IDoubleHistoricalEntry nullEntry = c.getEntryIfPresentUnadjusted(nullKey);
            final IDoubleHistoricalEntry lazyEntry = c.getEntryIfPresentUnadjusted(lazyKey);
            presentPresent = present != null && present.isValuePresent();
            presentLoaded = present != null && present.isLoaded();
            nullPresent = nullEntry != null && nullEntry.isValuePresent();
            nullLoaded = nullEntry != null && nullEntry.isLoaded();
            lazyPresent = lazyEntry != null && lazyEntry.isValuePresent();
            lazyLoaded = lazyEntry != null && lazyEntry.isLoaded();
            scalar = "v0=" + Double.doubleToRawLongBits(c.query().getValue(base));
        } else if (cache instanceof GenericIntegerCache) {
            final GenericIntegerCache c = (GenericIntegerCache) cache;
            loads = c.loads.get();
            size = c.size();
            final IGenericHistoricalEntry<Integer> present = c.getEntryIfPresentUnadjusted(base);
            final IGenericHistoricalEntry<Integer> nullEntry = c.getEntryIfPresentUnadjusted(nullKey);
            final IGenericHistoricalEntry<Integer> lazyEntry = c.getEntryIfPresentUnadjusted(lazyKey);
            presentPresent = present != null && present.isValuePresent();
            presentLoaded = true;
            nullPresent = nullEntry != null && nullEntry.isValuePresent();
            nullLoaded = false;
            lazyPresent = lazyEntry != null && lazyEntry.isValuePresent();
            lazyLoaded = false;
            scalar = "v0=" + c.query().getValue(base);
        } else if (cache instanceof TypedIntegerCache) {
            final TypedIntegerCache c = (TypedIntegerCache) cache;
            loads = c.loads.get();
            size = c.size();
            final IIntegerHistoricalEntry present = c.getEntryIfPresentUnadjusted(base);
            final IIntegerHistoricalEntry nullEntry = c.getEntryIfPresentUnadjusted(nullKey);
            final IIntegerHistoricalEntry lazyEntry = c.getEntryIfPresentUnadjusted(lazyKey);
            presentPresent = present != null && present.isValuePresent();
            presentLoaded = present != null && present.isLoaded();
            nullPresent = nullEntry != null && nullEntry.isValuePresent();
            nullLoaded = nullEntry != null && nullEntry.isLoaded();
            lazyPresent = lazyEntry != null && lazyEntry.isValuePresent();
            lazyLoaded = lazyEntry != null && lazyEntry.isLoaded();
            scalar = "v0=" + c.query().getValue(base);
        } else if (cache instanceof GenericBooleanCache) {
            final GenericBooleanCache c = (GenericBooleanCache) cache;
            loads = c.loads.get();
            size = c.size();
            final IGenericHistoricalEntry<Boolean> present = c.getEntryIfPresentUnadjusted(base);
            final IGenericHistoricalEntry<Boolean> nullEntry = c.getEntryIfPresentUnadjusted(nullKey);
            final IGenericHistoricalEntry<Boolean> lazyEntry = c.getEntryIfPresentUnadjusted(lazyKey);
            presentPresent = present != null && present.isValuePresent();
            presentLoaded = true;
            nullPresent = nullEntry != null && nullEntry.isValuePresent();
            nullLoaded = false;
            lazyPresent = lazyEntry != null && lazyEntry.isValuePresent();
            lazyLoaded = false;
            scalar = "v0=" + c.query().getValue(base);
        } else {
            final TypedBooleanCache c = (TypedBooleanCache) cache;
            loads = c.loads.get();
            size = c.size();
            final IBooleanHistoricalEntry present = c.getEntryIfPresentUnadjusted(base);
            final IBooleanHistoricalEntry nullEntry = c.getEntryIfPresentUnadjusted(nullKey);
            final IBooleanHistoricalEntry lazyEntry = c.getEntryIfPresentUnadjusted(lazyKey);
            presentPresent = present != null && present.isValuePresent();
            presentLoaded = present != null && present.isLoaded();
            nullPresent = nullEntry != null && nullEntry.isValuePresent();
            nullLoaded = nullEntry != null && nullEntry.isLoaded();
            lazyPresent = lazyEntry != null && lazyEntry.isValuePresent();
            lazyLoaded = lazyEntry != null && lazyEntry.isLoaded();
            scalar = "v0=" + c.query().getValue(base);
        }
        metrics.append("loads=").append(loads).append('\n');
        metrics.append("size=").append(size).append('\n');
        metrics.append("present_state=").append(presentLoaded ? "loaded-present" : "unloaded-or-null")
                .append('\n');
        metrics.append("present_value_present=").append(presentPresent).append('\n');
        metrics.append("null_state=").append(nullLoaded ? "loaded-null" : "unloaded").append('\n');
        metrics.append("null_value_present=").append(nullPresent).append('\n');
        metrics.append("lazy_state=").append(lazyLoaded ? "loaded" : "unloaded").append('\n');
        metrics.append("lazy_value_present=").append(lazyPresent).append('\n');
        metrics.append(scalar).append('\n');
        metrics.append(sampleMetrics(cache, base));
        return metrics.toString();
    }

    //CHECKSTYLE:ON

    private static String sampleMetrics(final Object cache, final FDate base) {
        final StringBuilder out = new StringBuilder();
        if (cache instanceof GenericDoubleCache || cache instanceof TypedDoubleCache) {
            if (cache instanceof GenericDoubleCache) {
                final GenericDoubleCache c = (GenericDoubleCache) cache;
                for (int i = 0; i < SAMPLE_COUNT; i++) {
                    out.append("sample").append(i).append("=")
                            .append(Double.doubleToRawLongBits(c.query().getValue(base.addDays(i)))).append('\n');
                }
            } else {
                final TypedDoubleCache c = (TypedDoubleCache) cache;
                for (int i = 0; i < SAMPLE_COUNT; i++) {
                    out.append("sample").append(i).append("=")
                            .append(Double.doubleToRawLongBits(c.query().getValue(base.addDays(i)))).append('\n');
                }
            }
        } else if (cache instanceof GenericIntegerCache || cache instanceof TypedIntegerCache) {
            if (cache instanceof GenericIntegerCache) {
                final GenericIntegerCache c = (GenericIntegerCache) cache;
                for (int i = 0; i < SAMPLE_COUNT; i++) {
                    out.append("sample").append(i).append("=").append(c.query().getValue(base.addDays(i))).append('\n');
                }
            } else {
                final TypedIntegerCache c = (TypedIntegerCache) cache;
                for (int i = 0; i < SAMPLE_COUNT; i++) {
                    out.append("sample").append(i).append("=").append(c.query().getValue(base.addDays(i))).append('\n');
                }
            }
        } else {
            if (cache instanceof GenericBooleanCache) {
                final GenericBooleanCache c = (GenericBooleanCache) cache;
                for (int i = 0; i < SAMPLE_COUNT; i++) {
                    out.append("sample").append(i).append("=").append(c.query().getValue(base.addDays(i))).append('\n');
                }
            } else {
                final TypedBooleanCache c = (TypedBooleanCache) cache;
                for (int i = 0; i < SAMPLE_COUNT; i++) {
                    out.append("sample").append(i).append("=").append(c.query().getValue(base.addDays(i))).append('\n');
                }
            }
        }
        return out.toString();
    }

    private static class GenericDoubleCache extends AGenericHistoricalCache<Double> {

        private final AtomicInteger loads = new AtomicInteger();
        private volatile FDate lastLoadedKey;

        GenericDoubleCache() {
            setAlignKeys(true);
        }

        @Override
        protected Integer getInitialMaximumSize() {
            return null;
        }

        @Override
        public boolean isThreadSafe() {
            return true;
        }

        @Override
        public boolean isHighConcurrency() {
            return false;
        }

        @Override
        protected IEvaluateGenericFDate<Double> newLoadValue() {
            return key -> {
                lastLoadedKey = key.asFDate();
                return Double.valueOf(doublePayload(loads.getAndIncrement()));
            };
        }

        @Override
        protected FDate innerExtractKey(final Double value) {
            return lastLoadedKey;
        }

    }

    private static class TypedDoubleCache extends ADoubleHistoricalCache {

        private final AtomicInteger loads = new AtomicInteger();

        @Override
        protected Integer getInitialMaximumSize() {
            return null;
        }

        @Override
        public boolean isThreadSafe() {
            return true;
        }

        @Override
        public boolean isHighConcurrency() {
            return false;
        }

        @Override
        protected IEvaluateDoubleNullableFDate newLoadValue() {
            return key -> Double.valueOf(doublePayload(loads.getAndIncrement()));
        }

    }

    private static class GenericIntegerCache extends AGenericHistoricalCache<Integer> {

        private final AtomicInteger loads = new AtomicInteger();
        private volatile FDate lastLoadedKey;

        GenericIntegerCache() {
            setAlignKeys(true);
        }

        @Override
        protected Integer getInitialMaximumSize() {
            return null;
        }

        @Override
        public boolean isThreadSafe() {
            return true;
        }

        @Override
        public boolean isHighConcurrency() {
            return false;
        }

        @Override
        protected IEvaluateGenericFDate<Integer> newLoadValue() {
            return key -> {
                lastLoadedKey = key.asFDate();
                return Integer.valueOf(intPayload(loads.getAndIncrement()));
            };
        }

        @Override
        protected FDate innerExtractKey(final Integer value) {
            return lastLoadedKey;
        }

    }

    private static class TypedIntegerCache extends AIntegerHistoricalCache {

        private final AtomicInteger loads = new AtomicInteger();

        @Override
        protected Integer getInitialMaximumSize() {
            return null;
        }

        @Override
        public boolean isThreadSafe() {
            return true;
        }

        @Override
        public boolean isHighConcurrency() {
            return false;
        }

        @Override
        protected IEvaluateIntegerNullableFDate newLoadValue() {
            return key -> Integer.valueOf(intPayload(loads.getAndIncrement()));
        }

    }

    private static class GenericBooleanCache extends AGenericHistoricalCache<Boolean> {

        private final AtomicInteger loads = new AtomicInteger();
        private volatile FDate lastLoadedKey;

        GenericBooleanCache() {
            setAlignKeys(true);
        }

        @Override
        protected Integer getInitialMaximumSize() {
            return null;
        }

        @Override
        public boolean isThreadSafe() {
            return true;
        }

        @Override
        public boolean isHighConcurrency() {
            return false;
        }

        @Override
        protected IEvaluateGenericFDate<Boolean> newLoadValue() {
            return key -> {
                lastLoadedKey = key.asFDate();
                return Boolean.valueOf(booleanPayload(loads.getAndIncrement()));
            };
        }

        @Override
        protected FDate innerExtractKey(final Boolean value) {
            return lastLoadedKey;
        }

    }

    private static class TypedBooleanCache extends ABooleanHistoricalCache {

        private final AtomicInteger loads = new AtomicInteger();

        @Override
        protected Integer getInitialMaximumSize() {
            return null;
        }

        @Override
        public boolean isThreadSafe() {
            return true;
        }

        @Override
        public boolean isHighConcurrency() {
            return false;
        }

        @Override
        protected IEvaluateBooleanNullableFDate newLoadValue() {
            return key -> Boolean.valueOf(booleanPayload(loads.getAndIncrement()));
        }

    }

}
