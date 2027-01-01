package de.invesdwin.util.collections.loadingcache.historical.generic;

public interface IGenericHistoricalValue<V> {

    IGenericHistoricalEntry<? extends V> asHistoricalEntry();

}
