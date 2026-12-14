package de.invesdwin.util.concurrent.lock.file;

import java.io.File;
import java.nio.file.attribute.FileTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.lang.Files;
import de.invesdwin.util.time.date.millis.FDateMillis;

/**
 * The registry entry of a lock file belongs to the instance that acquired it, and only that instance may take it away.
 * This is not bookkeeping tidiness: every failed tryLock() runs unlock() as its cleanup, so a loser that wants the same
 * path evicts the entry of the instance that actually holds the lock - and hasLiveLocalInstance() is the honest "we
 * already own it" test behind the claim owner-string match in FileChannelLock.tryStealOrVerifyLock(). With the entry
 * gone, the next attempt replaces the holder's own claim file (REPLACE_EXISTING), the holder's OS lock ends up on an
 * unlinked inode, and two threads of ONE JVM hold the same "exclusive" file lock. Measured 2026-11-15 in a bounded-run
 * backtest suite on a dev box, where that let two threads stage the same live-calculated segment file at once.
 */
@NotThreadSafe
public class HeartbeatFileChannelLockIdentityTest {

    @TempDir
    private File tempDir;

    /**
     * The mechanism: a failed acquirer of the same path must leave the holder's registration alone.
     */
    @Test
    public void testAFailedAcquirerDoesNotEvictTheHoldersRegistration() throws Exception {
        final File lockFile = new File(tempDir, "eviction.lock");
        final Holder holder = startHolder(lockFile);
        try {
            Assertions.assertThat(holder.locked.get()).as("the holder must have the lock").isTrue();
            Assertions.assertThat(HeartbeatFileChannelLockRegistry.hasLiveLocalInstance(lockFile))
                    .as("the holder must be registered as a live local instance")
                    .isTrue();

            Assertions.assertThat(new HeartbeatFileChannelLock(lockFile).tryLock())
                    .as("a second thread may not take a held file lock")
                    .isFalse();
            Assertions.assertThat(HeartbeatFileChannelLockRegistry.hasLiveLocalInstance(lockFile))
                    .as("the failed acquirer must not have evicted the holder's registration")
                    .isTrue();
        } finally {
            holder.release();
        }
    }

    /**
     * The consequence the eviction enables: with the entry gone, the claim file still names this JVM as owner, so the
     * next attempt reads it as a stale claim of its own JVM and replaces it - after which the holder's OS lock sits on
     * an unlinked inode and a second instance of the SAME JVM holds the same lock.
     */
    @Test
    public void testNoSecondInstanceOfTheSameJvmCanHoldOneFileLock() throws Exception {
        final File lockFile = new File(tempDir, "steal.lock");
        final Holder holder = startHolder(lockFile);
        try {
            //this failed attempt is the evictor in the pre-fix code
            Assertions.assertThat(new HeartbeatFileChannelLock(lockFile).tryLock())
                    .as("a second thread may not take a held file lock")
                    .isFalse();
            final HeartbeatFileChannelLock wouldBeThief = new HeartbeatFileChannelLock(lockFile);
            Assertions.assertThat(wouldBeThief.tryLock())
                    .as("a third attempt must not steal the claim of a live instance of the same JVM - if it does, "
                            + "two threads hold one exclusive lock and the store's writers collide")
                    .isFalse();
            Assertions.assertThat(holder.locked.get())
                    .as("and the holder is still the only owner")
                    .isTrue();
            wouldBeThief.unlock();
        } finally {
            holder.release();
        }
    }

    /**
     * The guard must not turn the lock into a permanent denial.
     */
    @Test
    public void testTheLockIsAcquirableAgainAfterTheHolderReleases() throws Exception {
        final File lockFile = new File(tempDir, "release.lock");
        final Holder holder = startHolder(lockFile);
        holder.release();
        final HeartbeatFileChannelLock next = new HeartbeatFileChannelLock(lockFile);
        Assertions.assertThat(next.tryLock()).as("after the holder released, the lock must be acquirable again")
                .isTrue();
        next.unlock();
        Assertions.assertThat(HeartbeatFileChannelLockRegistry.hasLiveLocalInstance(lockFile))
                .as("and the released instance must leave nothing registered behind")
                .isFalse();
    }

    /**
     * The other evictor: the periodic heartbeat sweep removes an entry whenever a beat fails, and
     * FileChannelLock.touchHeartbeatUnchecked() answers false for ANY IOException - including for an instance that
     * still holds the lock. Running the real sweep against a holder whose heartbeat file cannot be written must
     * leave the registration in place, because that registration is what keeps a second instance of this JVM from
     * replacing the holder's own claim.
     */
    @Test
    public void testTheHeartbeatSweepKeepsTheEntryOfALockedInstance() throws Exception {
        final File directory = new File(tempDir, "sweep");
        Files.forceMkdir(directory);
        final File lockFile = new File(directory, "swept.lock");
        final Holder holder = startHolder(lockFile);
        try {
            Assertions.assertThat(holder.locked.get()).as("the holder must have the lock").isTrue();

            //Break only the beat: replace the heartbeat file with a DIRECTORY of the same name, so writing it (or
            //reading the owner out of it) throws IOException while the claim file stays exactly as the holder left it.
            //Deleting the claim instead would be a different - and legitimate - situation: a fresh acquisition.
            final File heartbeatFile = new File(directory, "swept.heartbeat");
            Assertions.assertThat(heartbeatFile).as("the holder must have written its heartbeat").exists();
            Files.deleteNative(heartbeatFile);
            Assertions.assertThat(heartbeatFile.mkdir())
                    .as("the test must be able to plant the un-writable path")
                    .isTrue();

            HeartbeatFileChannelLockRegistry.updateHeartbeats();

            Assertions.assertThat(HeartbeatFileChannelLockRegistry.hasLiveLocalInstance(lockFile))
                    .as("a failed beat must not evict the entry of an instance that still holds the lock")
                    .isTrue();
            Assertions.assertThat(new HeartbeatFileChannelLock(lockFile).tryLock())
                    .as("and while that entry stands, no second instance of this JVM may take the lock")
                    .isFalse();
        } finally {
            holder.release();
        }
    }

    /**
     * The other way the sweep can die: the task is scheduled with {@code scheduleAtFixedRate} (:158), and a repeating
     * task that throws is cancelled for good - the returned future is never read, so nothing anywhere reports it. One
     * poisoning registration would then stop the beat of EVERY lock this JVM holds, and after
     * {@code HEARTBEAT_TIMEOUT} (two minutes, :32) another process is free to steal those still-live claims while this
     * one still believes it holds them. So each entry is contained on its own and the sweep keeps going.
     * <p>
     * The entry that threw is left in place, not evicted: a beat that failed is not a claim that was given up, and the
     * next sweep tries it again.
     */
    @Test
    public void testTheHeartbeatSweepSurvivesAPoisonedEntryAndStillBeatsTheRest() throws Exception {
        final File poisonDir = new File(tempDir, "poison");
        final File healthyDir = new File(tempDir, "healthy");
        Files.forceMkdir(poisonDir);
        Files.forceMkdir(healthyDir);
        final File poisonFile = new File(poisonDir, "poisoned.lock");
        final File healthyFile = new File(healthyDir, "healthy.lock");

        final Holder poison = startHolder(new PoisonedHeartbeatLock(poisonFile));
        final Holder healthy = startHolder(healthyFile);
        try {
            Assertions.assertThat(poison.locked.get()).as("the poisoning instance must hold its lock").isTrue();
            Assertions.assertThat(healthy.locked.get()).as("the healthy instance must hold its lock").isTrue();

            //Back-date the healthy beat, so "it was beaten again" is something the cell can read off the disk.
            final File heartbeatFile = new File(healthyDir, "healthy.heartbeat");
            Assertions.assertThat(heartbeatFile).as("the holder must have written its heartbeat").exists();
            java.nio.file.Files.setLastModifiedTime(heartbeatFile.toPath(),
                    FileTime.fromMillis(FDateMillis.nowMillis() - 60000L));
            final long beatenBefore = heartbeatFile.lastModified();

            updateHeartbeatsExpectingNoThrow();

            final long beatenAfter = heartbeatFile.lastModified();
            Assertions.assertThat(beatenAfter).as("the sweep must still beat the healthy registration").isGreaterThan(
                    beatenBefore);
            Assertions.assertThat(FDateMillis.nowMillis() - beatenAfter)
                    .as("and the beat must be a fresh one, not the back-dated stamp")
                    .isLessThan(5000L);

            Assertions.assertThat(HeartbeatFileChannelLockRegistry.hasLiveLocalInstance(poisonFile))
                    .as("an entry whose beat threw must not be evicted - a failed beat is not a given-up claim")
                    .isTrue();

            //A production heartbeat loop that dies takes the whole JVM's claims down with it; the direct second call
            //models the next scheduled run and must be answered just the same.
            updateHeartbeatsExpectingNoThrow();
            Assertions.assertThat(HeartbeatFileChannelLockRegistry.hasLiveLocalInstance(healthyFile))
                    .as("a second sweep must find the healthy registration still live")
                    .isTrue();
        } finally {
            poison.release();
            healthy.release();
        }
    }

    /** The sweep call of the cell above: the fix is that this line does not propagate. */
    private static void updateHeartbeatsExpectingNoThrow() {
        try {
            HeartbeatFileChannelLockRegistry.updateHeartbeats();
        } catch (final Throwable t) {
            Assertions.fail("the heartbeat sweep died with [" + t + "] - in production that cancels the fixed-rate "
                    + "task for the whole JVM, so every claim this process holds stops beating", t);
        }
    }

    /** A registration whose beat throws: the shape the sweep has to survive, modelled directly. */
    @NotThreadSafe
    private static final class PoisonedHeartbeatLock extends HeartbeatFileChannelLock {

        private PoisonedHeartbeatLock(final File lockFile) {
            super(lockFile);
        }

        @Override
        boolean touchHeartbeat() {
            throw new IllegalStateException("poisoned heartbeat of " + getFile());
        }
    }

    /**
     * The killed-holder state, modelled directly: a claim file that is PRESENT, freshly touched, and owned by someone
     * else - which is exactly what a `kill -9`, an OOM kill or a surefire fork timeout leaves behind, because the OS
     * reclaims the file lock when the process dies but nothing removes the claim.
     * <p>
     * The mtime rule in tryStealOrVerifyLock cannot tell that from a live writer's claim, so before this fix the key
     * stayed unclaimable for the full HEARTBEAT_TIMEOUT (two minutes) after every killed holder - measured downstream
     * as the timeseriesdb update lock refusing every later attempt of the same key while the file lock was
     * demonstrably free, which is one of the shapes behind a parallel suite parking on retry exhaustion.
     * <p>
     * The rule this pins: when the OS itself grants us the file lock, the claim's mtime is no longer evidence of
     * anything - a live owner would have blocked the grant - so the claim is taken by replace-and-verify. The safety
     * half of that is the cell above: a LIVE holder still blocks the acquirer, because the OS grant fails there.
     */
    @Test
    public void testAFreshLeftoverClaimOfADeadHolderIsStolenUnderTheOsLock() throws Exception {
        final File lockFile = new File(tempDir, "killed-holder.lock");
        //the state a dead process leaves: claim present, mtime NOW, owner some other JVM
        java.nio.file.Files.writeString(lockFile.toPath(), aDeadHolderOnThisMachine());
        Assertions.assertThat(lockFile.lastModified())
                .as("the leftover claim must look fresh, that is the whole point")
                .isGreaterThan(FDateMillis.nowMillis() - 60000L);
        Assertions.assertThat(HeartbeatFileChannelLockRegistry.hasLiveLocalInstance(lockFile))
                .as("and this JVM must have no live instance owning it")
                .isFalse();

        final HeartbeatFileChannelLock acquirer = new HeartbeatFileChannelLock(lockFile);
        try {
            Assertions.assertThat(acquirer.tryLock())
                    .as("with the OS lock free, a fresh leftover claim must not wedge the key: "
                            + acquirer.getLastTryLockFailureReason())
                    .isTrue();
            Assertions.assertThat(Files.readFileToString(lockFile).trim())
                    .as("the stolen claim must now name this JVM")
                    .isEqualTo(HeartbeatFileChannelLockRegistry.HEARTBEAT_OWNER);
        } finally {
            acquirer.close();
        }

        Assertions.assertThat(new HeartbeatFileChannelLock(lockFile).tryLock())
                .as("and after the holder released, the next acquirer takes it as a matter of course")
                .isTrue();
    }

    /**
     * The boundary of the takeover, and the reason it is host-scoped: a leftover claim from ANOTHER machine, fresh
     * by mtime and with a fresh heartbeat, must keep being refused. On shared storage a granted LOCAL file lock is
     * not evidence about a remote holder - remote locking can be unreliable, absent, or scoped per client - so there
     * the heartbeat timeout remains the only authority. This cell is what stops the takeover from becoming a way to
     * preempt a live writer on another node.
     */
    @Test
    public void testAFreshClaimOfAnotherMachineIsNeverPreemptedByALocalOsGrant() throws Exception {
        final File lockFile = new File(tempDir, "remote-holder.lock");
        java.nio.file.Files.writeString(lockFile.toPath(), "4242@some-other-host_"
                + java.util.UUID.randomUUID());
        final File heartbeatFile = new File(tempDir, "remote-holder.heartbeat");
        java.nio.file.Files.writeString(heartbeatFile.toPath(), "4242@some-other-host_"
                + java.util.UUID.randomUUID());

        final HeartbeatFileChannelLock acquirer = new HeartbeatFileChannelLock(lockFile);
        try {
            Assertions.assertThat(acquirer.tryLock())
                    .as("a remote machine's fresh claim must survive a local OS grant")
                    .isFalse();
            Assertions.assertThat(acquirer.getLastTryLockFailureReason())
                    .as("and the refusal must name the host boundary as the reason, not an accident")
                    .isEqualTo("CLAIM_HELD_BY_OTHER_MACHINE");
        } finally {
            acquirer.close();
        }
    }

    /** The owner string of a JVM on THIS machine that is no longer alive. */
    private static String aDeadHolderOnThisMachine() {
        final String own = HeartbeatFileChannelLockRegistry.HEARTBEAT_OWNER;
        return "99999" + own.substring(own.indexOf('@'));
    }

    @NotThreadSafe
    private static final class Holder {

        private final AtomicBoolean locked = new AtomicBoolean();
        private final CountDownLatch ready = new CountDownLatch(1);
        private final CountDownLatch release = new CountDownLatch(1);
        private final Thread thread;

        private Holder(final HeartbeatFileChannelLock lock) {
            this.thread = new Thread(() -> {
                locked.set(lock.tryLock());
                ready.countDown();
                try {
                    release.await();
                } catch (final InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                lock.unlock();
            }, "heartbeat-lock-holder");
        }

        private void start() {
            thread.start();
            try {
                ready.await();
            } catch (final InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        private void release() throws InterruptedException {
            release.countDown();
            thread.join(10000);
        }
    }

    private Holder startHolder(final File lockFile) {
        return startHolder(new HeartbeatFileChannelLock(lockFile));
    }

    private Holder startHolder(final HeartbeatFileChannelLock lock) {
        final Holder holder = new Holder(lock);
        holder.start();
        return holder;
    }
}
