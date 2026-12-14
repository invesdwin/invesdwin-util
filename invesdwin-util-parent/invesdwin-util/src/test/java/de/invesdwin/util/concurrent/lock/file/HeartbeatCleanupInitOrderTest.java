package de.invesdwin.util.concurrent.lock.file;

import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;

/**
 * Pins the initialisation cycle that left the registry's stale-temp sweep dead:
 * {@link AtomicNioFileChannelContext}'s static initialiser used to read
 * {@link HeartbeatFileChannelLockRegistry#HEARTBEAT_OWNER}, while that class's static initialiser constructs two
 * {@link AtomicNioFileChannelContext} instances. A JVM that reaches the pair from the context side therefore built the
 * registry's plain cleanup context before {@code TMP_CLEANUP_INTERVAL} and {@code TMP_CLEANUP_TIMEOUT} were assigned,
 * and every sweep pass afterwards threw NullPointerException.
 */
@NotThreadSafe
public class HeartbeatCleanupInitOrderTest {

    /**
     * The order can only be controlled in a fresh JVM, so the probe runs as a child process that reaches
     * {@link AtomicNioFileChannelContext} first and reports what configuration the registry's static contexts ended up
     * with. Arm: point {@code AtomicNioFileChannelContext.TMP_SUFFIX_BASE} back at
     * {@code HeartbeatFileChannelLockRegistry.HEARTBEAT_OWNER} and this cell goes red (probe rc=1,
     * {@code interval=null timeout=null} for TMP_CLEANUP_CONTEXT).
     */
    @Test
    public void testCleanupContextsAreConfiguredWhenTheContextClassIsReachedFirst() throws Exception {
        final String javaBin = ProcessHandle.current().info().command().orElse("java");
        final String classpath = ManagementFactory.getRuntimeMXBean().getClassPath();
        Assertions.checkTrue(classpath != null && !classpath.isEmpty(), "no classpath to hand to the probe JVM");
        final Process process = new ProcessBuilder(javaBin, "-cp", classpath,
                LockClaimOwnerInitOrderMain.class.getName()).redirectErrorStream(true).start();
        final String out;
        try (InputStream in = process.getInputStream()) {
            out = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        final int rc = process.waitFor();
        Assertions.assertThat(rc).as("probe output: %s", out).isZero();
        //the plain context must carry the class constants, the anonymous one its own heartbeat timings
        Assertions.assertThat(out).as("probe output: %s", out).contains("TMP_CLEANUP_CONTEXT tmpCleanupInterval=P1D");
        Assertions.assertThat(out).as("probe output: %s", out).contains("TMP_CLEANUP_CONTEXT tmpCleanupTimeout=PT12H");
        Assertions.assertThat(out).as("probe output: %s", out)
                .contains("HEARTBEAT_CLEANUP_CONTEXT tmpCleanupInterval=PT30S");
    }

    /**
     * Structural half of the same pin: the context class must not name the registry at all, because any static
     * reference re-opens the cycle regardless of which constant it reads.
     */
    @Test
    public void testContextClassHoldsNoReferenceToTheRegistry() throws Exception {
        try (InputStream in = AtomicNioFileChannelContext.class.getResourceAsStream(
                "AtomicNioFileChannelContext.class")) {
            Assertions.checkTrue(in != null, "the context class file is not on the test classpath");
            final String constantPool = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
            Assertions.assertThat(constantPool).as(
                    "a context-to-registry static edge re-opens the initialisation cycle the probe cell reproduces")
                            .doesNotContain("HeartbeatFileChannelLockRegistry");
        }
    }

}
