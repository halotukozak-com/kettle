package kettle.consumer.kodein

import org.kodein.di.*

import scala.jdk.CollectionConverters.*

object ShapeProbe:
  def run: String =
    val di = DI(
      false,
      b =>
        bindSingleton[Array[Int]](b)(null, null, false, _ => Array(1))
        bindSingleton[Array[String]](b)(null, null, false, _ => Array("a"))
        bindSingleton[Int => Int](b)(null, null, false, _ => (i: Int) => i)
    )
    di.container.tree.bindings.keySet.asScala.map(_.`type`.toString).toList.sorted[String].mkString("\n")
