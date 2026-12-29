package kettle.consumer.unitlambda

import halotukozak.kettle.runtime.*
import kettle.sample.{each, eachNamed, once, pair}

object Consumer {
  def run: String = {
    val out = new StringBuilder
    each(3, block = (i: Int) => out.append(i).append(','))
    each(2, 10, (i: Int) => out.append(i).append(','))
    each(2)((i: Int) => out.append(i).append(';'))
    each(2, (i: Int) => out.append(i).append('!'))
    eachNamed(2, (i: Int) => out.append(i).append('#'))
    once(() => out.append("once"))
    val unitValue: Int => Unit = i => { out.append(i).append('@'); () }
    each(2, block = (i: Int) => { out.append(i).append('$'); () })
    each(2, unitValue)
    each(2)(unitValue)
    once(() => ())
    pair(1, block = (a: Int, b: Int) => { out.append(a + b).append('%'); () })
    pair(1, block = (a: Int, b: Int) => out.append(a + b).append('&'))
    out.toString
  }
}
