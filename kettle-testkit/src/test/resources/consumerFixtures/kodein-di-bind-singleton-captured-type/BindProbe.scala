package kettle.consumer.kodein

import org.kodein.di.*

import scala.jdk.CollectionConverters.*

object BindProbe:
  def run: String =
    val di = DI(
      false,
      b =>
        bindSingleton[Map[String, List[String]]](b)(null, null, false, _ => Map.empty)
        bindSingleton[List[String]](b)(null, null, false, _ => Nil)
        bindSingleton[String](b)(null, null, false, _ => "hello")
        bindSingleton[List[Int]](b)(null, null, false, _ => Nil)
        bindSingleton[List[Long]](b)(null, null, false, _ => Nil)
    )
    di.container.tree.bindings.keySet.asScala.map(_.`type`.toString).toList.sorted[String].mkString("\n")
