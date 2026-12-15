package kettle.consumer.kodein

import org.kodein.di.*

import scala.reflect.ClassTag

object AbstractProbe:
  private def bindGeneric[T: ClassTag](b: DI.Builder, value: T): Unit =
    bindSingleton[T](b)(null, null, false, _ => value)

  def run: String =
    val di = DI(false, b => bindGeneric[List[String]](b, Nil))
    di.container.tree.bindings.keySet.toString
