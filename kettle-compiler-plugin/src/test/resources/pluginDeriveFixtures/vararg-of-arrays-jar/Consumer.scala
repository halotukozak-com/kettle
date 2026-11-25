package kettle.consumer.varargarrays

import kettle.sample.*

object Consumer {
  private def attempt(label: String)(body: => Any): String =
    try String.valueOf(body)
    catch { case e: Exception => s"$label!${e.getClass.getSimpleName}:${e.getMessage}" }

  def run: String = {
    val ab: Array[String] = Array("a", "b")
    val c: Array[String] = Array("c")
    val fromScala = List(
      attempt("countArrays")(countArrays(ab, c)),
      attempt("countArraysEmpty")(countArrays[String]()),
      attempt("joinRows")(joinRows(ab, c)),
      attempt("sumRows")(sumRows(Array(1, 2), Array(3))),
      attempt("depth")(depth(Array(Array(1, 2)), Array(Array(3), Array.emptyIntArray))),
      attempt("width")(Matrix.width(ab, c)),
      attempt("firstCells")(Matrix.firstCells(ab, c)),
      attempt("total")(new Grid(Array(Array(1, 2), Array(4))).total()),
      attempt("plus")(new Grid(Array(Array(5))).plus(Array(ab, c))),
      attempt("cells")(Grid.cells(Array(1L, 2L), Array(3L)))
    ).mkString(",")
    fromScala + "|" + kotlinDirect()
  }
}
