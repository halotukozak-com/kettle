import kotlinx.coroutines.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicReference

object CancelSpike {
    // Mimics a "thin facade" .cancel() called from Scala: takes the real Job, calls its real cancel(),
    // nothing else -- proving the architecture needs no reimplemented cancellation semantics.
    @JvmStatic
    fun facadeCancel(job: Job) {
        job.cancel()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val startedLatch = CountDownLatch(1)
        val outcome = AtomicReference<String>("NOT_SET")
        val scope = CoroutineScope(Dispatchers.Default)
        val job = scope.launch {
            try {
                startedLatch.countDown()
                delay(30_000)
                outcome.set("DELAY_COMPLETED_NO_CANCEL")
            } catch (e: CancellationException) {
                outcome.set("CAUGHT_CANCELLATION:" + e.message)
                throw e
            }
        }
        startedLatch.await()
        Thread.sleep(200)
        // The "Scala-facade-side" call: a bare Job reference, cancel() invoked exactly as a thin
        // Scala wrapper around kotlinx.coroutines.Job would.
        facadeCancel(job)
        runBlocking {
            job.join()
        }
        println("JOB_IS_CANCELLED=" + job.isCancelled)
        println("JOB_IS_COMPLETED=" + job.isCompleted)
        println("OUTCOME=" + outcome.get())
        scope.cancel()
    }
}
