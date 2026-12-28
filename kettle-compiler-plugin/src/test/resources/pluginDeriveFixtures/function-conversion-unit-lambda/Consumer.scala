package kettle.consumer.unitlambda

import halotukozak.kettle.runtime.*
import kettle.sample.{each, eachNamed, once}

object Consumer {
  def run: String = {
    val out = new StringBuilder
    each(3, block = (i: Int) => { out.append(i).append(','); () })
    each(2, 10, (i: Int) => out.append(i).append(','))
    each(2)((i: Int) => out.append(i).append(';'))
    each(2, (i: Int) => { out.append(i).append('!'); () })
    eachNamed(2, (i: Int) => out.append(i).append('#'))
    once(() => out.append("once"))
    out.toString
  }
}
