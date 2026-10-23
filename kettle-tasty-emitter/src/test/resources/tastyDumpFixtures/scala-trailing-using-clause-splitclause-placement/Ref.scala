package kettle.reference3

opaque type Suspended = AnyRef

trait Continuation[T]

def suspendNoArgs()(using c: Continuation[Int]): Int | Suspended = ???
def suspendWithArgs(x: Int, y: String)(using c: Continuation[Int]): Int | Suspended = ???
