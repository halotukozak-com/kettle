package kettle.sample

import java.util.concurrent.atomic.AtomicReference

typealias Atomic<T> = AtomicReference<T>

var <T> Atomic<T>.value: T
    get() = get()
    set(v) {
        set(v)
    }
