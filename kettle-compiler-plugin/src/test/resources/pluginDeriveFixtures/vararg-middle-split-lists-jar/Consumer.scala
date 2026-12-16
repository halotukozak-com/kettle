package kettle.consumer.varargmiddlesplit

import kettle.sample.{clash, make, plain}

object Consumer {
  private def kclass(c: Class[?]): kotlin.reflect.KClass[?] = kotlin.jvm.JvmClassMappingKt.getKotlinClass(c)

  def run: String = {
    val bare = make[String]()
    val named = make[java.lang.Integer]("n", true)
    val withInterfaces = make[String](kclass(classOf[Runnable]), kclass(classOf[Comparable[?]]))
    val spread = make[String](Seq(kclass(classOf[Runnable]))*)
    val relaxed = make[String]("r", false, kclass(classOf[Runnable]))(true)
    val parts = plain("a", "b", "c")
    val suffixed = plain("a", "b")("?")
    val clashes = List(
      clash(1, 5, 7, 8)(i => i + 1),
      clash(1)(7, 8)(i => i + 1),
      clash(1)(i => i + 1),
      clash(1, 5)(i => i + 1)
    ).mkString(";")
    List(
      bare.value, bare.interfaces.toString, named.name, named.relaxed.toString,
      withInterfaces.interfaces.toString, spread.interfaces.toString, relaxed.unitFun.toString,
      parts, suffixed, clashes
    ).mkString(",")
  }
}
