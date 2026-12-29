package kettle.consumer.anyresultregression

import halotukozak.kettle.runtime.*
import kettle.sample.*

object Consumer {
  def run: String = {
    val out = new StringBuilder
    each(2, block = (i: Int) => out.append(i).append(','))
    out.append(mapped(1, block = (i: Int) => i.toString)).append(',')
    out.append(anything(1, block = (i: Int) => i * 3)).append(',')
    takesAny(a => out.append(a).append(','))
    out.append(laterInt(1, i => i + 1)).append(',')
    out.append(later(2, block = i => "s" + i)).append(',')
    val f: kotlin.jvm.functions.Function1[Int, Any] = (i: Int) => i
    out.append(f.invoke(5))
    out.toString
  }
}
