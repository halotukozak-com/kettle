package kettle.consumer.kodein

import org.kodein.di.*

object GenericConstructorProbe:
  def bind[F[_]](value: F[Int]): DI = DI(false, b => bindSingleton(b)[F[Int]](null, null, false, _ => value))

  def run: String = bind[List](Nil).toString
