package kettle.consumer.suspendcurriedjar

import halotukozak.kettle.runtime.*
import kettle.sample.{run1, run2, tick}

object Consumer {
  def run: String = {
    val out = new StringBuilder
    List(
      run1(1)(i => i + 1),
      run2(1)(i => i + 7),
      run2(1, 5)(i => i + 7),
      run1(1, (i: Int) => i + 1),
      run2(1)((i: Int) => i + 1),
      tick("t")(() => { out.append("x"); () }).length
    ).mkString("|") + out.toString
  }
}
