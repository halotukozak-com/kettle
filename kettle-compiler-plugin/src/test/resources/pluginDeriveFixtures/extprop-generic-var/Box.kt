package kettle.sample

class Box<T>(var item: T)

var <T> Box<T>.value: T
    get() = item
    set(v) {
        item = v
    }
