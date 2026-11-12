object EmptyUse:
  def a(): Int = Plain(3).twice()
  def b(): String = NoPackageKt.greet("x")
  def c(): Int = Reg.id()
