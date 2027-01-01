package de.invesdwin.util.math.expression.lambda;

import de.invesdwin.util.time.date.IFDateProvider;

@FunctionalInterface
public interface IEvaluateBooleanNullableFDate {

    /**
     * null is interpreted as loaded-null; the default primitive value stays a legal present value.
     */
    Boolean evaluateBooleanNullable(IFDateProvider key);

}
