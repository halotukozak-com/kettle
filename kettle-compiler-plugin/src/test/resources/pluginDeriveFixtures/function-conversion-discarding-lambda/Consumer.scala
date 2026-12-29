package kettle.consumer.discard

import halotukozak.kettle.runtime.*
import kettle.sample.{each, keep}

object Consumer {
  def run: String = {
    val out = new StringBuilder
    each(3, block = (i: Int) => out.append(i).append(','))
    each(2, (i: Int) => out.append(i).append('^'))
    each(2, 10, (i: Int) => out.append(i).append('~'))
    each(2)((i: Int) => out.append(i).append(';'))
    out.append(keep(2, (i: Int) => i.toString))
    out.toString
  }
}
