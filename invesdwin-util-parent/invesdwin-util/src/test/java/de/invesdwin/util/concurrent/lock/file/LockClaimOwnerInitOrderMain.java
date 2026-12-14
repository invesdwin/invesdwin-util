package de.invesdwin.util.concurrent.lock.file;

import java.lang.reflect.Field;

import javax.annotation.concurrent.ThreadSafe;

/**
 * Launched in its OWN JVM by {@link HeartbeatCleanupInitOrderTest}, because the defect this pins is a class-
 * initialisation ORDER: the probe reaches {@link AtomicNioFileChannelContext} first - the side that used to pull
 * {@link HeartbeatFileChannelLockRegistry} into existence in the middle of its own initialisation - and then reports
 * the cleanup configuration the registry's two static contexts actually ended up with. Exit code 0 means both contexts
 * carry their interval and timeout; 1 means one of them was built half-initialised.
 */
@ThreadSafe
public final class LockClaimOwnerInitOrderMain {

    private LockClaimOwnerInitOrderMain() {}

    public static void main(final String[] args) throws Exception {
        Class.forName(AtomicNioFileChannelContext.class.getName());
        boolean ok = true;
        for (final String contextField : new String[] { "TMP_CLEANUP_CONTEXT", "HEARTBEAT_CLEANUP_CONTEXT" }) {
            final Field declared = HeartbeatFileChannelLockRegistry.class.getDeclaredField(contextField);
            declared.setAccessible(true);
            final Object context = declared.get(null);
            ok &= report(contextField, context, "tmpCleanupInterval");
            ok &= report(contextField, context, "tmpCleanupTimeout");
        }
        //CS:OFF Regexp
        System.out.println("PROBE " + (ok ? "ok" : "null-cleanup-config")); //SUPPRESS CHECKSTYLE single line
        //CS:ON Regexp
        System.exit(ok ? 0 : 1);
    }

    private static boolean report(final String contextField, final Object context, final String field)
            throws Exception {
        final Field declared = AtomicNioFileChannelContext.class.getDeclaredField(field);
        declared.setAccessible(true);
        final Object value = declared.get(context);
        //CS:OFF Regexp
        System.out.println("CHECK " + contextField + " " + field + "=" + value); //SUPPRESS CHECKSTYLE single line
        //CS:ON Regexp
        return value != null;
    }

}
