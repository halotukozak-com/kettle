package kettle.consumer.kodein

import org.kodein.di.*

import scala.jdk.CollectionConverters.*

object FactoryProbe:
  def run: String =
    val di = DI(
      false,
      b =>
        bindFactory(b)[Int, List[String]](null, null, (_, n) => List.fill(n)("x"))
        bindFactory(b)[String, Map[String, Int]](null, null, (_, s) => Map(s -> s.length))
    )
    di.container.tree.bindings.keySet.asScala.map(key => s"${key.argType} -> ${key.`type`}").toList.sorted[String].mkString("\n")
