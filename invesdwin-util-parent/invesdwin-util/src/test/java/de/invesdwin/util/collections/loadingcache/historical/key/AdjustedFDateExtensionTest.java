package de.invesdwin.util.collections.loadingcache.historical.key;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.loadingcache.historical.AHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.key.internal.ANonRecursivePullingHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.query.index.IndexedFDate;
import de.invesdwin.util.lang.reflection.Reflections;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDateBuilder;
import de.invesdwin.util.time.date.ImmutableFDate;

//CHECKSTYLE:OFF
@NotThreadSafe
public class AdjustedFDateExtensionTest {
    //CHECKSTYLE:ON

    private static final long DAY_MILLIS = 24L * 60L * 60L * 1000L;
    private static final long BASE_MILLIS = FDateBuilder.newDate(2000, 1, 1).millisValue();

    @SuppressWarnings("deprecation")
    @Test
    public void matchingExtensionIsReusedAndMismatchedProviderReplacesIt() {
        final FixtureCache cache = new FixtureCache();
        final Provider provider1 = new Provider(cache);
        final FDate raw = day(5);
        final FDate first = provider1.newAlreadyAdjustedKey(raw);
        Assertions.assertThat(first).isInstanceOf(AdjustedFDate.class);
        Assertions.assertThat(raw.getExtension()).isSameAs(first);
        Assertions.assertThat(AdjustedFDate.newAdjustedKey(provider1, raw))
                .as("a raw key carrying the matching AdjustedFDate extension reuses the extension")
                .isSameAs(first);

        final Provider provider2 = new Provider(cache);
        final FDate replaced = AdjustedFDate.newAdjustedKey(provider2, raw);
        Assertions.assertThat(replaced).isNotSameAs(first).isInstanceOf(AdjustedFDate.class);
        Assertions.assertThat(raw.getExtension()).isSameAs(replaced);
        Assertions.assertThat(AdjustedFDate.isAdjustedKey(provider2, raw)).isTrue();
        Assertions.assertThat(AdjustedFDate.isAdjustedKey(provider1, raw)).isFalse();
    }

    @SuppressWarnings({ "deprecation", "unchecked" })
    @Test
    public void immutableFDateSuppressesAndDropsExtensions() {
        final FixtureCache cache = new FixtureCache();
        final Provider provider = new Provider(cache);

        final ImmutableFDate plantedImmutable = ImmutableFDate.valueOf(day(8));
        final Object planted = new Object();
        Reflections.setFieldValue(plantedImmutable, "extension", planted);
        Assertions.assertThat(plantedImmutable.getExtension())
                .as("ImmutableFDate.getExtension deliberately hides even an inherited extension field")
                .isNull();

        final ImmutableFDate immutable = ImmutableFDate.valueOf(day(9));
        final Object marker = new Object();
        immutable.setExtension(marker);
        Assertions.assertThat((Object) Reflections.getFieldValue(immutable, "extension"))
                .as("ImmutableFDate.setExtension is a no-op and stores no extension reference")
                .isNull();
        Assertions.assertThat(immutable.getExtension()).isNull();

        final IndexedFDate wrapped = IndexedFDate.maybeWrap(immutable);
        Assertions.assertThat(wrapped).isNotNull();
        Assertions.assertThat(immutable.getExtension()).isNull();
        Assertions.assertThat((Object) Reflections.getFieldValue(immutable, "extension")).isNull();

        final FDate adjusted = AdjustedFDate.newAdjustedKey(provider, immutable);
        Assertions.assertThat(adjusted).isInstanceOf(AdjustedFDate.class);
        Assertions.assertThat(immutable.getExtension()).isNull();
        Assertions.assertThat((Object) Reflections.getFieldValue(immutable, "extension")).isNull();
    }

    private static FDate day(final int day) {
        return new FDate(BASE_MILLIS + day * DAY_MILLIS, 0);
    }

    private static final class Provider extends ANonRecursivePullingHistoricalCacheAdjustKeyProvider {
        Provider(final AHistoricalCache<?> parent) {
            super(parent);
        }

        @Override
        protected FDate innerGetHighestAllowedKey() {
            return null;
        }
    }

    private static final class FixtureCache extends AHistoricalCache<FDate> {
        @Override
        protected IEvaluateGenericFDate<FDate> newLoadValue() {
            return pKey -> pKey.asFDate();
        }

        @Override
        protected FDate innerExtractKey(final FDate value) {
            return value;
        }
    }
}
