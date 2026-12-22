package kettle.sample

interface Counter {
    var n: Int
}

class KotlinCounter : Counter {
    override var n: Int = 100
}

fun bump(counter: Counter): Int {
    counter.n += 1
    return counter.n
}
