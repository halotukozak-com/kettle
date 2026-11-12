package kettle.sample

class Job(val weight: Int) : Comparable<Job>, Runnable {
    var ran = false

    override fun compareTo(other: Job): Int = weight.compareTo(other.weight)

    override fun run() {
        ran = true
    }
}

fun <T> runHeavier(a: T, b: T): String where T : Comparable<T>, T : Runnable {
    val heavier = if (a >= b) a else b
    heavier.run()
    return "ran"
}
