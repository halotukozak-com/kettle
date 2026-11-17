package kettle.sample

class Counter(var n: Int)

var Counter.doubledN: Int
    get() = n * 2
    set(v) {
        n = v / 2
    }
