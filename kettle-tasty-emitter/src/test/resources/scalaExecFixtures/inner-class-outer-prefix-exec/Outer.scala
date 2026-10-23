package kettle.ref

class Outer(val label: String):
  class Inner(val n: Int):
    def describe: String = label + ":" + n

object OuterProbe:
  def run: String =
    val o = new Outer("L")
    val i = new o.Inner(5)
    i.describe
