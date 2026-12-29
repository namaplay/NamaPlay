package com.namaplay.app.utils

import java.util.Collections
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Visible probe work queues ahead of background prefetch,
 * and a visible row joining a probe prefetch started
 * promotes it (ProbePriority). Deterministic: one permit,
 * a holder that blocks until released, and queue-length
 * polling instead of sleeps.
 */
class ProbePriorityGateTest {

    private suspend fun awaitWaiters(gate: PriorityGate, count: Int) {
        withTimeout(5_000) {
            while (gate.waiterCount < count) delay(5)
        }
    }

    @Test fun visibleJumpsQueuedPrefetch() = runBlocking {
        val gate = PriorityGate(1)
        val order = Collections.synchronizedList(mutableListOf<String>())
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val holder = async(Dispatchers.Default) {
            gate.withPermit(ProbePriority.VISIBLE) {
                started.complete(Unit)
                release.await()
                order.add("holder")
            }
        }
        started.await()
        val prefetch = async(Dispatchers.Default) {
            gate.withPermit(ProbePriority.PREFETCH) { order.add("prefetch") }
        }
        awaitWaiters(gate, 1)
        val visible = async(Dispatchers.Default) {
            gate.withPermit(ProbePriority.VISIBLE) { order.add("visible") }
        }
        awaitWaiters(gate, 2)
        release.complete(Unit)
        listOf(holder, prefetch, visible).awaitAll()
        assertEquals(listOf("holder", "visible", "prefetch"), order)
    }

    @Test fun fifoWithinEachPriority() = runBlocking {
        val gate = PriorityGate(1)
        val order = Collections.synchronizedList(mutableListOf<String>())
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val holder = async(Dispatchers.Default) {
            gate.withPermit(ProbePriority.PREFETCH) {
                started.complete(Unit)
                release.await()
                order.add("holder")
            }
        }
        started.await()
        val queued = mutableListOf<kotlinx.coroutines.Deferred<Unit>>()
        val specs = listOf(
            "prefetch-1" to ProbePriority.PREFETCH,
            "visible-1" to ProbePriority.VISIBLE,
            "prefetch-2" to ProbePriority.PREFETCH,
            "visible-2" to ProbePriority.VISIBLE
        )
        for ((index, spec) in specs.withIndex()) {
            val (name, priority) = spec
            queued.add(async(Dispatchers.Default) {
                gate.withPermit(priority) { order.add(name); Unit }
            })
            awaitWaiters(gate, index + 1)
        }
        release.complete(Unit)
        (listOf(holder) + queued).awaitAll()
        assertEquals(
            listOf(
                "holder", "visible-1", "visible-2",
                "prefetch-1", "prefetch-2"
            ),
            order
        )
    }

    @Test fun promotionRaisesQueuedPrefetchBehindQueuedVisible() = runBlocking {
        val gate = PriorityGate(1)
        val order = Collections.synchronizedList(mutableListOf<String>())
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val holder = async(Dispatchers.Default) {
            gate.withPermit(ProbePriority.VISIBLE) {
                started.complete(Unit)
                release.await()
                order.add("holder")
            }
        }
        started.await()
        val visible = async(Dispatchers.Default) {
            gate.withPermit(ProbePriority.VISIBLE) { order.add("visible") }
        }
        awaitWaiters(gate, 1)
        val promoted = async(Dispatchers.Default) {
            gate.withPermit(ProbePriority.PREFETCH, token = "url-a") {
                order.add("promoted")
            }
        }
        awaitWaiters(gate, 2)
        val prefetch = async(Dispatchers.Default) {
            gate.withPermit(ProbePriority.PREFETCH) { order.add("prefetch") }
        }
        awaitWaiters(gate, 3)
        // A visible row joined the in-flight probe for url-a.
        gate.promote("url-a")
        release.complete(Unit)
        listOf(holder, visible, promoted, prefetch).awaitAll()
        assertEquals(
            listOf("holder", "visible", "promoted", "prefetch"),
            order
        )
    }

    @Test fun promotionBeforeQueueingIsRemembered() = runBlocking {
        val gate = PriorityGate(1)
        val order = Collections.synchronizedList(mutableListOf<String>())
        // The visible row joined before the probe queued.
        gate.promote("url-b")
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val holder = async(Dispatchers.Default) {
            gate.withPermit(ProbePriority.VISIBLE) {
                started.complete(Unit)
                release.await()
                order.add("holder")
            }
        }
        started.await()
        val prefetch = async(Dispatchers.Default) {
            gate.withPermit(ProbePriority.PREFETCH) { order.add("prefetch") }
        }
        awaitWaiters(gate, 1)
        val promoted = async(Dispatchers.Default) {
            gate.withPermit(ProbePriority.PREFETCH, token = "url-b") {
                order.add("promoted")
            }
        }
        awaitWaiters(gate, 2)
        release.complete(Unit)
        listOf(holder, prefetch, promoted).awaitAll()
        assertEquals(listOf("holder", "promoted", "prefetch"), order)
    }

    @Test fun cancelledWaiterDoesNotLeakThePermit() = runBlocking {
        val gate = PriorityGate(1)
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val holder = async(Dispatchers.Default) {
            gate.withPermit(ProbePriority.VISIBLE) {
                started.complete(Unit)
                release.await()
            }
        }
        started.await()
        val waiter = async(Dispatchers.Default) {
            gate.withPermit(ProbePriority.PREFETCH) { }
        }
        awaitWaiters(gate, 1)
        waiter.cancel()
        release.complete(Unit)
        holder.await()
        // The permit is free again for the next probe.
        withTimeout(5_000) {
            gate.withPermit(ProbePriority.VISIBLE) { }
        }
        assertEquals(0, gate.waiterCount)
    }
}
