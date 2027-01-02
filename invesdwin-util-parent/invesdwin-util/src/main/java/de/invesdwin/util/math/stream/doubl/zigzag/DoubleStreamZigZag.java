package de.invesdwin.util.math.stream.doubl.zigzag;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.error.UnknownArgumentException;
import de.invesdwin.util.math.Doubles;
import de.invesdwin.util.math.decimal.scaled.Percent;
import de.invesdwin.util.math.decimal.scaled.PercentScale;
import de.invesdwin.util.math.stream.doubl.IDoubleStreamAlgorithm;

@NotThreadSafe
public class DoubleStreamZigZag implements IDoubleStreamAlgorithm {

    public static final Percent DEFAULT_REVERSAL_THRESHOLD = new Percent(5D, PercentScale.PERCENT);
    private final double reversalThresholdRate;
    private long troughIndex = 0;
    private double trough = Double.NaN;
    private long peakIndex = 0;
    private double peak = Double.NaN;
    private long curIndex = 0;
    private double current = Double.NaN;
    private double previous = Double.NaN;
    private PriceDirection direction;

    public DoubleStreamZigZag() {
        this(DEFAULT_REVERSAL_THRESHOLD);
    }

    public DoubleStreamZigZag(final Percent reversalThreshold) {
        Assertions.assertThat(reversalThreshold).isGreaterThan(Percent.ZERO_PERCENT);
        this.reversalThresholdRate = reversalThreshold.getRate();
    }

    public DoubleStreamZigZag(final DoubleStreamZigZag copy) {
        this.reversalThresholdRate = copy.reversalThresholdRate;
        this.troughIndex = copy.troughIndex;
        this.trough = copy.trough;
        this.peakIndex = copy.peakIndex;
        this.peak = copy.peak;
        this.curIndex = copy.curIndex;
        this.current = copy.current;
        this.previous = copy.previous;
        this.direction = copy.direction;
    }

    @Override
    public double process(final double value) {
        curIndex++;
        if (Doubles.isNaN(peak)) {
            peak = value;
            peakIndex = curIndex;
            trough = value;
            troughIndex = curIndex;
            direction = null;
        }
        final double reversalReference;
        final PriceDirection currentDirection = getDirection();
        switch (currentDirection) {
        case RISING:
            if (value > peak) {
                peak = value;
                peakIndex = curIndex;
                reversalReference = Double.NaN;
                direction = null;
            } else {
                reversalReference = peak;
            }
            break;
        case FALLING:
            if (value < trough) {
                trough = value;
                troughIndex = curIndex;
                reversalReference = Double.NaN;
                direction = null;
            } else {
                reversalReference = trough;
            }
            break;
        case UNCHANGED:
            //does not matter which side
            reversalReference = peak;
            break;
        default:
            throw UnknownArgumentException.newInstance(PriceDirection.class, currentDirection);
        }
        if (!Doubles.isNaN(reversalReference)) {
            final double change = Percent.relativeDifferenceRate(reversalReference, value);
            if (Doubles.abs(change) >= reversalThresholdRate) {
                if (Doubles.isPositive(change)) {
                    if (currentDirection != PriceDirection.RISING) {
                        //reference point was a trough, so we were falling before
                        peak = value;
                        peakIndex = curIndex;
                        previous = current;
                        current = trough;
                        direction = null;
                    }
                } else {
                    if (currentDirection != PriceDirection.FALLING) {
                        //reference point was a peak, so we were rising before
                        trough = value;
                        troughIndex = curIndex;
                        previous = current;
                        current = peak;
                        direction = null;
                    }
                }
            }
        }
        return Double.NaN;
    }

    public boolean isEmpty() {
        return curIndex == 0;
    }

    public double getTrough() {
        final PriceDirection direction = getDirection();
        switch (direction) {
        case UNCHANGED:
            return Double.NaN;
        case FALLING:
            //current is a peak, previous was trough
            return previous;
        case RISING:
            //current is a trough, previous was peak
            return current;
        default:
            throw UnknownArgumentException.newInstance(PriceDirection.class, direction);
        }
    }

    public double getPeak() {
        final PriceDirection direction = getDirection();
        switch (direction) {
        case UNCHANGED:
            return Double.NaN;
        case FALLING:
            //current is a trough, previous was peak
            return current;
        case RISING:
            //current is a peak, previous was trough
            return previous;
        default:
            throw UnknownArgumentException.newInstance(PriceDirection.class, direction);
        }
    }

    public double getCurrent() {
        return current;
    }

    public double getPrevious() {
        return previous;
    }

    public PriceDirection getDirection() {
        if (direction == null) {
            direction = newDirection();
        }
        return direction;
    }

    private PriceDirection newDirection() {
        if (Doubles.isNaN(trough) || Doubles.isNaN(peak)) {
            return PriceDirection.UNCHANGED;
        } else if (troughIndex < peakIndex) {
            return PriceDirection.RISING;
        } else if (peakIndex < troughIndex) {
            return PriceDirection.FALLING;
        } else {
            return PriceDirection.UNCHANGED;
        }
    }

}
