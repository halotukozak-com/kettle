package kettle.ref

def newRef[T](initial: T): AtomicRef[T] = new java.util.concurrent.atomic.AtomicReference[T](initial)
def newLock(): Lock = new java.util.concurrent.locks.ReentrantLock()
