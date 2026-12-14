package de.invesdwin.util.concurrent.lock.file;

import java.lang.management.ManagementFactory;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.lang.UUIDs;
import de.invesdwin.util.lang.string.Strings;

/**
 * The identity this JVM writes into every lock claim and heartbeat file, and the token the temp-file staging name is
 * built from.
 *
 * <p>
 * <b>Why it is not a constant of {@link HeartbeatFileChannelLockRegistry}:</b> one initialisation cycle.
 * {@link AtomicNioFileChannelContext}'s static initialiser reads the owner (for {@code TMP_SUFFIX_BASE}), and the
 * registry's static initialiser constructs two {@link AtomicNioFileChannelContext} instances. When a JVM reaches these
 * classes from the context side, the registry is initialised in the middle of the context's own initialisation, so the
 * registry's plain cleanup context is constructed before {@code TMP_CLEANUP_INTERVAL} and {@code TMP_CLEANUP_TIMEOUT}
 * have been assigned - both stay null for the life of the JVM, and the stale-temp sweep then dies with a
 * NullPointerException on every pass (measured on a live JVM that reached the classes that way, 2026-12-14). A neutral
 * holder removes the context-to-registry edge, so neither class's initialisation can observe the other half-built.
 */
@ThreadSafe
public final class LockClaimOwner {

    /**
     * Append UUID to ensure uniqueness even if PID@Hostname (e.g. 1@localhost) matches exactly across containers.
     */
    public static final String OWNER = Strings.truncate(ManagementFactory.getRuntimeMXBean().getName(), 50)
            + "_" + UUIDs.newPseudoRandomUUID();

    private LockClaimOwner() {}

}
