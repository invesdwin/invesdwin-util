package de.invesdwin.util.math.expression.lambda;

import de.invesdwin.util.time.date.IFDateProvider;

@FunctionalInterface
public interface IEvaluateIntegerNullableFDate {

    /**
     * Double.NaN is interpreted as null.
     */
    Integer evaluateIntegerNullable(IFDateProvider key);

}
