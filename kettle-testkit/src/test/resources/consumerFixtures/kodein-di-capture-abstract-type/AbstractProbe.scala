package kettle.consumer.kodein

import halotukozak.kettle.runtime.reflect.KTypeOf
import org.kodein.di.*

import scala.jdk.CollectionConverters.*

object AbstractProbe:
  private def bindGeneric[T](b: DI.Builder, value: T)(using KTypeOf[T]): Unit =
    bindSingleton[T](b)(null, null, false, _ => value)

  def run: String =
    val di = DI(false, b => bindGeneric[List[String]](b, Nil))
    di.container.tree.bindings.keySet.asScala.map(_.`type`.toString).toList.sorted[String].mkString("\n")
