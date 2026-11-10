package kettle.sample

class A(val x: Int)
class B(val y: Int)

object AExt { fun A.show(): Int = x }
object BExt { fun B.show(): Int = y }
