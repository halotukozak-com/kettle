import lib.Lib
object Run:
  def main(args: Array[String]): Unit =
    println(Lib.size(Array("a", "b")))
    println(Lib.size(Array(1, 2, 3)))
    println(Lib.sizeStar(Array("a")))
    println(Lib.useAlias((1, 2)) + Lib.useBox(List("x")))
    println(Lib.parsesEmptyInput()); println(Lib.plus(1)); println(Lib.dotted())
