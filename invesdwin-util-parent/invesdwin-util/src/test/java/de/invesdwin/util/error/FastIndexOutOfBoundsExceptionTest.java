package de.invesdwin.util.error;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.streams.expandable.AccessibleByteArrayInputStream;

@NotThreadSafe
public class FastIndexOutOfBoundsExceptionTest {

    @Test
    public void testStacklessByDefaultAndCatchableAsArrayIndexOutOfBounds() {
        final boolean debugBefore = Throwables.isDebugStackTraceEnabled();
        //CHECKSTYLE:OFF - this test owns the debug switch and restores it in finally, like ThrowablesTest
        try {
            Throwables.setDebugStackTraceEnabled(false);
            final FastIndexOutOfBoundsException fast = FastIndexOutOfBoundsException.getInstance("index=%s", 7);
            Assertions.assertThat(FastIndexOutOfBoundsException.getInstance("other")).isEqualTo(fast);
            Assertions.assertThat(fast.getStackTrace().length).isEqualTo(0);
            Assertions.assertThat(fast).isInstanceOf(ArrayIndexOutOfBoundsException.class);
            Assertions.assertThat(fast).isInstanceOf(IndexOutOfBoundsException.class);
            int caught = 0;
            try {
                throw fast;
            } catch (final ArrayIndexOutOfBoundsException e) {
                caught++;
                Assertions.assertThat(e).isEqualTo(fast);
            }
            Assertions.assertThat(caught).isEqualTo(1);

            Throwables.setDebugStackTraceEnabled(true);
            final FastIndexOutOfBoundsException debug = FastIndexOutOfBoundsException.getInstance("index=%s", 7);
            Assertions.assertThat(debug).isNotEqualTo(fast);
            Assertions.assertThat(debug.getMessage()).contains("index=7");
            Assertions.assertThat(debug.getStackTrace().length).isNotEqualTo(0);
        } finally {
            Throwables.setDebugStackTraceEnabled(debugBefore);
        }
        //CHECKSTYLE:ON
    }

    @Test
    public void testExpressionFunctionBoundsThrowsStacklessFastException() {
        final boolean debugBefore = Throwables.isDebugStackTraceEnabled();
        //CHECKSTYLE:OFF - this test owns the debug switch and restores it in finally, like ThrowablesTest
        try {
            Throwables.setDebugStackTraceEnabled(false);
            FastIndexOutOfBoundsException caught = null;
            try {
                new AccessibleByteArrayInputStream(new byte[0]).readShort();
            } catch (final RuntimeException e) {
                Assertions.assertThat(e).isInstanceOf(FastIndexOutOfBoundsException.class);
                caught = (FastIndexOutOfBoundsException) e;
            }
            Assertions.assertThat(caught).isNotNull();
            Assertions.assertThat(caught.getStackTrace().length).isEqualTo(0);
        } finally {
            Throwables.setDebugStackTraceEnabled(debugBefore);
        }
        //CHECKSTYLE:ON
    }

}
