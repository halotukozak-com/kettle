package kettle.consumer.kodein

import org.kodein.di.*

import scala.jdk.CollectionConverters.*

object ShapeProbe:
  def run: String =
    val di = DI(
      false,
      b =>
        bindSingleton(b)[Array[Int]](null, null, false, _ => Array(1))
        bindSingleton(b)[Array[String]](null, null, false, _ => Array("a"))
        bindSingleton(b)[Int => Int](null, null, false, _ => (i: Int) => i)
    )
    di.container.tree.bindings.keySet.asScala.map(_.`type`.toString).toList.sorted[String].mkString("\n")
