package kettle.consumer.kodein

import org.kodein.di.*

object UnionProbe:
  def bind[A](value: List[A | String]): DI = DI(false, b => bindSingleton[List[A | String]](b)(null, null, false, _ => value))

  def run: String = bind[Int](Nil).toString
