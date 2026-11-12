package app

object NamedUse:
  def a(): Int = Plain(3).twice()
  def b(): String = NoPackageKt.greet("x")
