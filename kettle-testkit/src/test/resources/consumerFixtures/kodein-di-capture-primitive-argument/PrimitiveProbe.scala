package kettle.consumer.kodein

import org.kodein.di.*

import scala.jdk.CollectionConverters.*

object PrimitiveProbe:
  def run: String =
    val di = DI(
      false,
      b =>
        bindSingleton[List[Int]](b)(null, null, false, _ => List(1))
        bindSingleton[List[Long]](b)(null, null, false, _ => List(2L))
    )
    di.container.tree.bindings.keySet.asScala.map(_.`type`.toString).toList.sorted[String].mkString("\n")
