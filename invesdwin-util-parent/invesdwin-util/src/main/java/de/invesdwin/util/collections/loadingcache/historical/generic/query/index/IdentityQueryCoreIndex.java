package de.invesdwin.util.collections.loadingcache.historical.generic.query.index;

import javax.annotation.concurrent.Immutable;

@Immutable
public class IdentityQueryCoreIndex extends QueryCoreIndex {

    private final int queryCoreIdentityHashCode;

    public IdentityQueryCoreIndex(final int queryCoreIdentityHashCode, final QueryCoreIndex delegate) {
        this(queryCoreIdentityHashCode, delegate.getModCount(), delegate.getIndex());
    }

    public IdentityQueryCoreIndex(final int queryCoreIdentityHashCode, final int modCount, final int index) {
        super(modCount, index);
        this.queryCoreIdentityHashCode = queryCoreIdentityHashCode;
    }

    public int getQueryCoreIdentityHashCode() {
        return queryCoreIdentityHashCode;
    }

}
