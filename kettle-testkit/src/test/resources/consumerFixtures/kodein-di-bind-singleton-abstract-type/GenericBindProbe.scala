package kettle.consumer.kodein

import org.kodein.di.*

object GenericBindProbe:
  def bind[T](value: T): DI = DI(false, b => bindSingleton[T](b)(null, null, false, _ => value))

  def run: String = bind("hello").toString
