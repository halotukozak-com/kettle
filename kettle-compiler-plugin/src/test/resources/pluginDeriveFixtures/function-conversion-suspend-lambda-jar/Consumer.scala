package kettle.consumer.susplambda

import halotukozak.kettle.runtime.*
import kettle.sample.{run1, run2}

object Consumer {
  def run: String = {
    val named = run1(1, block = i => i + 1)
    val plain = run1(1, i => i + 2)
    val omittedDefaultNamed = run2(1, block = i => i + 3)
    val omittedDefault = run2(1, i => i + 4)
    val explicitDefault = run2(1, 2, i => i + 5)
    val explicitDefaultNamed = run2(1, 2, block = i => i + 6)
    List(named, plain, omittedDefaultNamed, omittedDefault, explicitDefault, explicitDefaultNamed).mkString("|")
  }
}
