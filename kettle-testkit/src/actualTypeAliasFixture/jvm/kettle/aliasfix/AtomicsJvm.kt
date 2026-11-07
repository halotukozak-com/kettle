package kettle.aliasfix

import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.ReentrantLock

actual typealias AtomicRef<T> = AtomicReference<T>

typealias Lock = ReentrantLock

fun newLock(): Lock = ReentrantLock()

fun <T> jvmRef(initial: T): AtomicRef<T> = AtomicReference(initial)
