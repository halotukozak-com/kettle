package halotukozak.kettle.util

import com.sun.management.ThreadMXBean
import java.lang.management.ManagementFactory

private const val WARM_UP_RUNS = 3
private const val MEASURED_RUNS = 3

private val threadBean: ThreadMXBean = ManagementFactory.getPlatformMXBean(ThreadMXBean::class.java)

/**
 * The number of bytes the calling thread allocated while running [block]: [block] runs [WARM_UP_RUNS] times
 * unmeasured so class loading and lazy initialisation stay out of the figure, then [MEASURED_RUNS] times, and the
 * smallest measured run is returned. The count is per thread, so work [block] hands to another thread is not
 * included; a caller that needs a specific thread (for example one with a small stack) calls this from that thread.
 */
fun allocatedBytes(block: () -> Unit): Long {
    repeat(WARM_UP_RUNS) { block() }
    val threadId = Thread.currentThread().threadId()
    return (1..MEASURED_RUNS).minOf {
        val before = threadBean.getThreadAllocatedBytes(threadId)
        block()
        threadBean.getThreadAllocatedBytes(threadId) - before
    }
}
