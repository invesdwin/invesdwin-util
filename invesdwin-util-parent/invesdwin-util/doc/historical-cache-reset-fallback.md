# Historical cache query resets and query semantics

`AHistoricalCache` and `AGapHistoricalCache` keep a window of prior entries in `CachedHistoricalCacheQueryCore`, plus a cached prior result that can be sliced for repeated queries. `TrailingHistoricalCacheQueryCore` wraps that core for gap-walking queries and alternates with it when a source is filled from leaves. `AContinuousRecursiveHistoricalCacheQuery` and `AUnstableRecursiveHistoricalCacheQuery` maintain separate recursion scratch state for indicators whose values depend on earlier calculated values.

## Reset fallbacks

`ResetCacheException` and `ResetCacheRuntimeException` are stackless recovery signals (with stack traces only when `Throwables.isDebugStackTraceEnabled()`). They are caught by the owning query core or recursive query, which discards inconsistent scratch state and retries; they are not caller-facing failures.

| Path | Throwing site | Recovery |
| --- | --- | --- |
| Stale cached result while updating entries | `ACachedResultHistoricalCacheQueryCore.updateCachedPreviousResult` | `CachedHistoricalCacheQueryCore.getPreviousEntriesListUnlocked` increments `countResets`, logs WARN, calls `resetForRetry()` and retries once; a second reset fails loudly with a warning and RuntimeException |
| Cached result tail differs from entries tail | `ACachedResultHistoricalCacheQueryCore.determineConsistentLastCachedEntryKey` via `assertSameLastKey` | same path as above |
| Prepended batch is not strictly ascending, or its last entry is not before the first cached entry | `CachedHistoricalCacheQueryCore.prependCachedEntries` | same path as above |
| Recursive scratch lacks an intermediate value between `firstRecursionKey` and `lastRecursionKey` | `duringRecursion` | `retryGetPreviousValueByRecursion` increments `countResets`, logs WARN, resets recursion scratch and parent cache, and retries once; persistent failures retry with one-second recovery sleeps up to `MAX_TRIES` |
| Recursive key iteration ends at a different key than `lastRecursionKey` | `internalGetPreviousValueByRecursion` | handled by the same recursive recovery path |
| Recursive query receives `previousKey` after `key` | entry validation before recovery starts | fails fast with IllegalArgumentException and performs no reset retry |

`CachedHistoricalCacheQueryCore.resetForRetry()` clears the entries window, delegate state, cached previous result and entry key; `ACachedEntriesHistoricalCacheQueryCore.resetForRetry()` replaces the entries list and increments the modification count. Every reset now logs a WARN immediately with the reset ordinal and exception details, including a retry-failure WARN when the recapture retry also resets. Recursive recovery counts each scratch reset once at the reset site and logs each recovery attempt separately, instead of counting the wrapping exception again in the outer catch.

### Trigger inventory and recovery boundaries

The framework itself throws reset signals from ten sites, none in `AGapHistoricalCache`:

| Signal and site | Natural condition | Recovery |
| --- | --- | --- |
| Checked `ResetCacheException`: `ACachedResultHistoricalCacheQueryCore.updateCachedPreviousResult` | A stale cached-result tail survives while entries are non-empty and a multi-entry result arrives; reachable under a suppressed/failed preceding reset, not a normal user query. | Cached core retries once after `resetForRetry()`; a second reset becomes `RuntimeException`. |
| Checked `ResetCacheException`: `ACachedResultHistoricalCacheQueryCore.assertSameLastKey` | Cached entries window tail disagrees with cached previous-result tail, e.g. after a far-reaching recursive or long backward query. | Same cached-core retry. |
| Checked `ResetCacheException`: the two guards in `CachedHistoricalCacheQueryCore.prependCachedEntries` | A prepended batch is out of order or crosses the cached window start, e.g. duplicate/unsorted provider keys or drifted windows. | Same cached-core retry. |
| Runtime `ResetCacheRuntimeException`: `duringRecursion` in both `AContinuousRecursiveHistoricalCacheQuery` and `AUnstableRecursiveHistoricalCacheQuery` | A nested recursion lookup requests a key missing from the active recursion window and outside the initial-value boundary, e.g. mixed time-frame/attach queries or eviction during recursion. | `retryGetPreviousValueByRecursion` resets recursion scratch, clears the parent cache and retries once; a second runtime reset becomes checked and the outer loop sleeps one second, up to `MAX_TRIES = 10`, then raises a non-reset `RuntimeException`. |
| Runtime `ResetCacheRuntimeException`: `internalGetPreviousValueByRecursion` in both recursive classes | The computed key sequence ends at a different key than `lastRecursionKey`, e.g. adjusted/shifted parent keys or a changing provider key set. | Same recursive recovery path. |
| Checked `ResetCacheException`: `retryGetPreviousValueByRecursion` in both recursive classes | Wraps a second `ResetCacheRuntimeException` encountered during recovery lookup. | Outer recursive retry after one-second sleep. |

The cached-result update invariant is checked after the single replacement owner resets cached-result fields, so the fault-injection guard remains armed. `AGapHistoricalCache` itself only clears its own bounds/lists; recursive recovery clears the parent cache explicitly after catching a runtime reset. Custom subclasses can construct and throw either reset type through their public constructors.

## Query lookup optimizations

- `AGapHistoricalCache`: `assertFurtherValuesSorting` raises `maxKeyInDB` only when a loaded tail is later than the cached bound; present-entry probes use one non-loading `getEntryIfPresent` lookup instead of `containsKey` plus full query dispatch; min/max initialization reuses the single wrapped entry produced by `readNewestEntryFromDB`; ordered adjacent values load their previous/next links through one map-resolution pair instead of four lookup/setter passes.
- Query cores and loops: `CachedHistoricalCacheQueryCore` replaces the window once per result via `updateCachedPreviousResult`, batches prepended entries into one `ArrayList.addAll(0, …)` and computes final-position `QueryCoreIndex` values directly. `GetPreviousEntryQueryLoop`/`GetNextEntryQueryLoop` reuse memoized links only when the wrapper carries them, falling back to `calculatePreviousKey`/`calculateNextKey` for gap wrappers; `GetNextEntryQueryLoop` lazily reads its bound.
- Range and iterable queries: the cached-range iterator snapshots the highest-allowed bound and carries the resolved current entry with iteration state, avoiding one provider refresh and duplicate current-entry fetch per yielded row; iterable-key `getEntries` skips null entries lazily so `getValues` no longer dereferences them; same/different-value scans use `Objects.equals` instead of per-candidate `Optional` wrappers. `ATimeRangeSkippingIterable.reverseIterator` delegates to a reverse-capable source or buffers a reverse fallback and applies the correct high/low bounds.
- Keys and allocations: `AdjustedFDate.newAdjustedKey` reuses a matching `AdjustedFDate` extension; `FDate` extraction bypasses the anonymous `IHistoricalValue` adapter; `recursive pulling` guards reset to `false` instead of removing their weak-thread-local reference every call; `Lists.removeRange` unwraps delegate lists to remove ranges from their root `ArrayList` in one shift.
- Deliberately retained: clearing `AGapHistoricalCache`'s load-further bounds was not applied because it raised supplier reads in the pinned gap tests without proving an incorrect result; `FilterDuplicateKeysList` already allocates capacity zero because its `newDelegate()` runs before the constructor assigns `initialCapacity`; delegate shift-key entries remain immutable because their parent query-core index slots must not be reused.

## Query-cache compatibility

Element-filtered queries produce a valid-key sequence that skips source keys; storing that sequence in the shared previous-result cache poisons later unfiltered queries. `ACachedEntriesHistoricalCacheQueryCore.isQueryCacheCompatible` accepts only the default disabled element filter. `CachedHistoricalCacheQueryCore` and `TrailingHistoricalCacheQueryCore` bypass the shared previous-result cache for a non-default element filter and run the uncached query path, leaving default-query cache state untouched.

Future-enabled and future-null assertion modes intentionally continue to share cached entries. Their filtering wrappers remove elements after the requested key, and the cached rows remain the unmodified source keys; tests that assert read counts across toggled assertion modes rely on this reuse.

## Regression coverage

`HistoricalCacheResetStressTest` drives sparse irregular source timestamps, duplicate supplier timestamps, future/future-null/assertion modes, element-filter switching, `putPreviousKey`, and default/trailing/limited/unlimited caches against independent oracles. Its fault-injection cells break the stale-result sentinel, tail-key and prepend invariants to prove reset-and-recovery and count one reset per fallback. `RecursiveResetFallbackTest` injects one scratch-loss event during recursive computation, verifies the recovered value and reset count, and verifies the fail-fast guard for a `previousKey` after `key` with zero retries, including the cached-entry fast path. `NoGapValuesMapAGapHistoricalCacheTest` pins the inverted max-bound regrow case (`testLoadedFurtherValuesExtendMaxKeyInDB`), and `HistoricalCacheLookupOptimizationTest` covers the `Optional.empty` previous-keys interceptor fallback, null maximum-size listener registration and iterable-key null skipping. `ATimeRangeSkippingIterableTest` pins reverse range order and plain-delegate fallback, while `HistoricalCacheLookupOptimizationTest` pins root-list range removal through `FilterDuplicateKeysList`.
