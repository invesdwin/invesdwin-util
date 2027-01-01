package de.invesdwin.util.math.expression.lambda.throwing;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.error.Throwables;
import de.invesdwin.util.math.expression.lambda.IEvaluateDoubleNullableFDate;
import de.invesdwin.util.time.date.IFDateProvider;

@Immutable
public class ThrowingEvaluateDoubleNullableFDate implements IEvaluateDoubleNullableFDate {

    private final Throwable throwable;

    public ThrowingEvaluateDoubleNullableFDate(final Throwable throwable) {
        this.throwable = throwable;
    }

    @Override
    public Double evaluateDoubleNullable(final IFDateProvider key) {
        throw Throwables.propagate(throwable);
    }

}
