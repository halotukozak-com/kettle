package kettle.sample.warehouse

import java.util.concurrent.CountDownLatch
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

class LoadingDock {
    private val arrived = CountDownLatch(1)
    fun signalArrival() { arrived.countDown() }
    fun awaitArrival() { arrived.await() }
}

suspend fun binLabel(sku: String, bin: Int): String = sku + "/bin-" + bin

class StockLedger(val onHand: Int) {
    suspend fun unitsOnHand(sku: String): Int = onHand

    suspend fun restock(sku: String, units: Int, dock: LoadingDock): String = suspendCoroutine { cont ->
        Thread({
            dock.awaitArrival()
            cont.resume(sku + ":" + (onHand + units) + "@" + Thread.currentThread().name)
        }, "kettle-dock-worker").start()
    }

    suspend fun rejectShipment(sku: String, dock: LoadingDock): String = suspendCoroutine { cont ->
        Thread({
            dock.awaitArrival()
            cont.resumeWith(Result.failure(IllegalStateException("shipment rejected for " + sku + "@" + Thread.currentThread().name)))
        }, "kettle-dock-worker").start()
    }
}
