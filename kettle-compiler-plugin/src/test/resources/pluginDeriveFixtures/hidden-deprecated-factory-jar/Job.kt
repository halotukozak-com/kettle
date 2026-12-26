package kettle.sample

interface Job {
    companion object Key
}

interface CompletableJob : Job

class JobImpl(val parent: Job?) : CompletableJob

fun Job(parent: Job? = null): CompletableJob = JobImpl(parent)

@Deprecated(level = DeprecationLevel.HIDDEN, message = "Kept for binary compatibility")
@JvmName("Job")
fun Job0(parent: Job? = null): Job = Job(parent)
