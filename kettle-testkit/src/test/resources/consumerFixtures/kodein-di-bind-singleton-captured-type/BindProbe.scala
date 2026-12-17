package kettle.consumer.kodein

import org.kodein.di.*

import scala.jdk.CollectionConverters.*

object BindProbe:
  def run: String =
    val di = DI(
      false,
      b =>
        bindSingleton(b)[Map[String, List[String]]](null, null, false, _ => Map.empty)
        bindSingleton(b)[List[String]](null, null, false, _ => Nil)
        bindSingleton(b)[String](null, null, false, _ => "hello")
        bindSingleton(b)[List[Int]](null, null, false, _ => Nil)
        bindSingleton(b)[List[Long]](null, null, false, _ => Nil)
    )
    di.container.tree.bindings.keySet.asScala.map(_.`type`.toString).toList.sorted[String].mkString("\n")
