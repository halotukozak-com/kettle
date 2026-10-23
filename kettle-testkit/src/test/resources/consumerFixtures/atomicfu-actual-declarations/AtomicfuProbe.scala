package kettle.consumer.atomicfu
object AtomicfuProbe:
  def run: String =
    val i: kotlinx.atomicfu.AtomicInt = kotlinx.atomicfu.atomic(5)
    val before = i.getAndIncrement()
    val cas = i.compareAndSet(6, 10)
    i.value = i.value + 1
    val r: kotlinx.atomicfu.AtomicRef[String] = kotlinx.atomicfu.atomic("a")
    r.value = "b"
    val b: kotlinx.atomicfu.AtomicBoolean = kotlinx.atomicfu.atomic(false)
    b.compareAndSet(false, true)
    val l: kotlinx.atomicfu.AtomicLong = kotlinx.atomicfu.atomic(7L)
    val arr = kotlinx.atomicfu.atomicArrayOfNulls[String](3)
    val lock: kotlinx.atomicfu.locks.ReentrantLock = new java.util.concurrent.locks.ReentrantLock()
    val sync: kotlinx.atomicfu.locks.SynchronizedObject = new Object()
    s"$before|$cas|${i.value}|${r.value}|${b.value}|${l.incrementAndGet()}|${arr.size}|${lock.isLocked}"
