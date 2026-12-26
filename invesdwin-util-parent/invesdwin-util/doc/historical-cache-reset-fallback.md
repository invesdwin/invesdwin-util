# Historical cache query resets and query semantics

`AHistoricalCache` and `AGapHistoricalCache` keep a window of prior entries in `CachedHistoricalCacheQueryCore`, plus a cached prior result that can be sliced for repeated queries. `TrailingHistoricalCacheQueryCore` wraps that core for gap-walking queries and alternates with it when a source is filled from leaves. `AContinuousRecursiveHistoricalCacheQuery` and `AUnstableRecursiveHistoricalCacheQuery` maintain separate recursion scratch state for indicators whose values depend on earlier calculated values.

## Reset fallbacks

`ResetCacheException` and `ResetCacheRuntimeException` are stackless recovery signals (with stack traces only when `Throwables.isDebugStackTraceEnabled()`). They are caught by the owning query core or recursive query, which discards inconsistent scratch state and retries; they are not caller-facing failures.

| Path | Throwing site | Recovery |
| --- | --- | --- |
| Stale cached result while updating entries | `ACachedResultHistoricalCacheQueryCore.updateCachedPreviousResult` | `CachedHistoricalCacheQueryCore.getPreviousEntriesListUnlocked` increments `countResets`, logs WARN, calls `resetForRetry()` and retries once; a second reset fails loudly with a warning and RuntimeException |
| Cached result tail differs from entries tail | `ACachedResultHistoricalCacheQueryCore.determineConsistentLastCachedEntryKey` via `assertSameLastKey` | same path as above |
| Prepended entry is not ordered before the first cached entry | `CachedHistoricalCacheQueryCore.prependCachedEntries` | same path as above |
| Recursive scratch lacks an intermediate value between `firstRecursionKey` and `lastRecursionKey` | `duringRecursion` | `retryGetPreviousValueByRecursion` increments `countResets`, logs WARN, resets recursion scratch and parent cache, and retries once; persistent failures retry with one-second recovery sleeps up to `MAX_TRIES` |
| Recursive key iteration ends at a different key than `lastRecursionKey` | `internalGetPreviousValueByRecursion` | handled by the same recursive recovery path |
| Recursive query receives `previousKey` after `key` | entry validation before recovery starts | fails fast with IllegalArgumentException and performs no reset retry |

`CachedHistoricalCacheQueryCore.resetForRetry()` clears the entries window, delegate state, cached previous result and entry key; `ACachedEntriesHistoricalCacheQueryCore.resetForRetry()` replaces the entries list and increments the modification count. Every reset now logs a WARN immediately with the reset ordinal and exception details, including a retry-failure WARN when the recapture retry also resets. Recursive recovery counts each scratch reset once at the reset site and logs each recovery attempt separately, instead of counting the wrapping exception again in the outer catch.

## Query-cache compatibility

Element-filtered queries produce a valid-key sequence that skips source keys; storing that sequence in the shared previous-result cache poisons later unfiltered queries. `ACachedEntriesHistoricalCacheQueryCore.isQueryCacheCompatible` accepts only the default disabled element filter. `CachedHistoricalCacheQueryCore` and `TrailingHistoricalCacheQueryCore` bypass the shared previous-result cache for a non-default element filter and run the uncached query path, leaving default-query cache state untouched.

Future-enabled and future-null assertion modes intentionally continue to share cached entries. Their filtering wrappers remove elements after the requested key, and the cached rows remain the unmodified source keys; tests that assert read counts across toggled assertion modes rely on this reuse.

## Regression coverage

`HistoricalCacheResetStressTest` drives sparse irregular source timestamps, duplicate supplier timestamps, future/future-null/assertion modes, element-filter switching, `putPreviousKey`, and default/trailing/limited/unlimited caches against independent oracles. Its fault-injection cells break the stale-result sentinel, tail-key and prepend invariants to prove reset-and-recovery and count one reset per fallback. `RecursiveResetFallbackTest` injects one scratch-loss event during recursive computation, verifies the recovered value and reset count, and verifies the fail-fast guard for a `previousKey` after `key` with zero retries.
