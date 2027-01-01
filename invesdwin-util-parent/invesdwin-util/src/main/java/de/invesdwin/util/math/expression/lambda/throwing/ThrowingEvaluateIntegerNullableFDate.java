package de.invesdwin.util.math.expression.lambda.throwing;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.error.Throwables;
import de.invesdwin.util.math.expression.lambda.IEvaluateIntegerNullableFDate;
import de.invesdwin.util.time.date.IFDateProvider;

@Immutable
public class ThrowingEvaluateIntegerNullableFDate implements IEvaluateIntegerNullableFDate {

    private final Throwable throwable;

    public ThrowingEvaluateIntegerNullableFDate(final Throwable throwable) {
        this.throwable = throwable;
    }

    @Override
    public Integer evaluateIntegerNullable(final IFDateProvider key) {
        throw Throwables.propagate(throwable);
    }

}
