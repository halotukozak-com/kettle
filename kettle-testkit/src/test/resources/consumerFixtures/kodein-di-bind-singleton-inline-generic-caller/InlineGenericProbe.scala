package kettle.consumer.kodein

import org.kodein.di.*

import scala.jdk.CollectionConverters.*

object InlineGenericProbe:
  inline def bindGeneric[T](b: DI.Builder, value: T): Unit =
    bindSingleton[T](b)(null, null, false, _ => value)

  def run: String =
    val di = DI(false, b => bindGeneric[List[String]](b, Nil))
    di.container.tree.bindings.keySet.asScala.map(_.`type`.toString).toList.sorted[String].mkString("\n")
