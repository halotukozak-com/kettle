package kettle.consumer.genericarray

import kettle.sample.*

object Consumer {
  private def attempt(label: String)(body: => Any): String =
    try String.valueOf(body)
    catch { case e: Throwable => s"$label!${e.getClass.getSimpleName}:${e.getMessage}" }

  def run: String = {
    val strings: Array[String] = Array("a", "b")
    val fromScala = List(
      attempt("firstOf")(firstOf(strings)),
      attempt("castArray")(castArray[String](strings).nn.length),
      attempt("castArrayNull")(castArray[String]("x")),
      attempt("swapped")(swapped(strings).mkString),
      attempt("secondOf")(strings.secondOf()),
      attempt("countOut")(countOut(strings)),
      attempt("countNullable")(countNullable(Array[String]("a", null, null))),
      attempt("totalLength")(totalLength(strings)),
      attempt("nested")(nested(Array(strings, strings))),
      attempt("countAll")(countAll(1, 2, 3)),
      attempt("firstItem")(Holder(strings).firstItem()),
      attempt("echo")(Holder(strings).echo(Array("e")).length),
      attempt("items")(Holder(strings).items.length),
      attempt("countMembers")(Holder(strings).countMembers(Array("x", "y", "z")))
    ).mkString(",")
    fromScala + "|" + kotlinDirect()
  }
}
