package com.namaplay.app.utils

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred

/**
 * Who is asking a probe for its answer.
 *
 * [VISIBLE] is a row/card/dialog on screen right now;
 * [PREFETCH] is background work (nearby-episode pre-reads,
 * the series average-duration sample) whose answer nobody
 * is staring at yet. When both queue for the same bounded
 * concurrency, visible work goes first and prefetch yields:
 * a sheet opening used to queue its first rows behind a
 * dozen background probes for episodes further down, so the
 * rows actually on screen landed last.
 */
enum class ProbePriority { VISIBLE, PREFETCH }

/**
 * A bounded-concurrency gate with priority queueing, shared
 * by the size and duration probes (one gate each, as their
 * semaphores were). At most [maxConcurrent] blocks run at
 * once; queued [ProbePriority.VISIBLE] waiters are granted
 * before queued [ProbePriority.PREFETCH] ones, FIFO within
 * a priority. Running work is never preempted — a prefetch
 * already reading its bounded window finishes; it is the
 * queue that reorders.
 *
 * [promote] raises a queued waiter to visible when a row
 * joins an in-flight probe that background work started
 * (the probes dedupe per URL, so the visible row awaits the
 * prefetch's probe — without promotion it would still wait
 * behind every other prefetch in the queue). Promotion is
 * remembered briefly when the probe has not queued yet, so
 * the race between "probe created" and "probe queued"
 * cannot lose it; [forget] drops that memory once the
 * probe completes.
 *
 * Cancellation-safe: a waiter cancelled while queued leaves
 * the queue; one cancelled in the instant it was granted
 * hands its permit to the next waiter instead of leaking it.
 */
internal class PriorityGate(private val maxConcurrent: Int) {

    private class Waiter(
        var priority: ProbePriority,
        var seq: Long,
        val token: Any?,
        val deferred: CompletableDeferred<Unit> = CompletableDeferred(),
        var granted: Boolean = false
    )

    private val lock = Any()
    private var running = 0
    private var nextSeq = 0L
    private val waiters = mutableListOf<Waiter>()
    private val promotedTokens = mutableSetOf<Any>()

    /** Queued waiter count; a test seam for queue ordering. */
    internal val waiterCount: Int
        get() = synchronized(lock) { waiters.size }

    suspend fun <T> withPermit(
        priority: ProbePriority,
        token: Any? = null,
        block: suspend () -> T
    ): T {
        acquire(priority, token)
        try {
            return block()
        } finally {
            release()
        }
    }

    private suspend fun acquire(priority: ProbePriority, token: Any?) {
        val waiter: Waiter?
        val toGrant: List<Waiter>
        synchronized(lock) {
            val effective = if (token != null &&
                promotedTokens.remove(token)
            ) {
                ProbePriority.VISIBLE
            } else {
                priority
            }
            if (running < maxConcurrent && waiters.isEmpty()) {
                running++
                waiter = null
                toGrant = emptyList()
            } else {
                waiter = Waiter(effective, nextSeq++, token)
                waiters.add(waiter)
                toGrant = grantLocked()
            }
        }
        toGrant.forEach { it.deferred.complete(Unit) }
        if (waiter == null) return
        try {
            waiter.deferred.await()
        } catch (e: CancellationException) {
            var handBack = false
            synchronized(lock) {
                if (waiter.granted) {
                    handBack = true
                } else {
                    waiters.remove(waiter)
                }
            }
            if (handBack) release()
            throw e
        }
    }

    private fun release() {
        val toGrant: List<Waiter>
        synchronized(lock) {
            running--
            toGrant = grantLocked()
        }
        toGrant.forEach { it.deferred.complete(Unit) }
    }

    /**
     * Grants free permits to the best waiters (visible
     * first, then FIFO). Caller holds [lock]; the returned
     * waiters are completed outside it.
     */
    private fun grantLocked(): List<Waiter> {
        val granted = mutableListOf<Waiter>()
        while (running < maxConcurrent && waiters.isNotEmpty()) {
            val next = waiters.minWithOrNull(
                compareBy<Waiter> { it.priority.ordinal }
                    .thenBy { it.seq }
            ) ?: break
            waiters.remove(next)
            next.granted = true
            running++
            granted.add(next)
        }
        return granted
    }

    /**
     * Raises the queued waiter carrying [token] to visible
     * priority (behind visible work already queued: it takes
     * a fresh sequence number). When no waiter carries the
     * token yet — the probe was created but has not queued,
     * or is already running — the promotion is remembered
     * and applied if/when it queues; [forget] clears it.
     */
    fun promote(token: Any) {
        synchronized(lock) {
            val waiter = waiters.firstOrNull { it.token == token }
            if (waiter == null) {
                promotedTokens.add(token)
            } else if (waiter.priority != ProbePriority.VISIBLE) {
                waiter.priority = ProbePriority.VISIBLE
                waiter.seq = nextSeq++
            }
        }
    }

    /** Drops a remembered promotion for a finished probe. */
    fun forget(token: Any) {
        synchronized(lock) { promotedTokens.remove(token) }
    }
}
