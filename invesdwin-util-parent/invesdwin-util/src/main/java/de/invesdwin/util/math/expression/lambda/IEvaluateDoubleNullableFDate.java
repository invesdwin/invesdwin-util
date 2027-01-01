package de.invesdwin.util.math.expression.lambda;

import de.invesdwin.util.time.date.IFDateProvider;

@FunctionalInterface
public interface IEvaluateDoubleNullableFDate {

    /**
     * Double.NaN is interpreted as null.
     */
    Double evaluateDoubleNullable(IFDateProvider key);

}
