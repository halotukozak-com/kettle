package kettle.consumer.anyresult

import halotukozak.kettle.runtime.*
import kettle.sample.*

object Consumer {
  def run: String = {
    val out = new StringBuilder
    out.append(keep(3, block = (i: Int) => i * 100)).append(' ')
    out.append(keep(3, block = i => i.toString)).append(' ')
    out.append(keep(3, 2, (i: Int) => i > 4)).append(' ')
    out.append(keep(3, block = (i: Int) => i.toLong * 3L)).append(' ')
    out.append(keep(3, block = (i: Int) => i / 2.0)).append(' ')
    out.append(keep(3, block = (i: Int) => ())).append(' ')
    out.append(plain(5, (i: Int) => i + 1)).append(' ')
    out.append(plain(5, i => "s" + i)).append(' ')
    out.append(curried(2)((i: Int) => i * 7)).append(' ')
    out.append(curried(2, 3)((i: Int) => i == 6)).append(' ')
    out.append(nullableResult((i: Int) => i * 2)).append(' ')
    out.append(nullableResult((i: Int) => null)).append(' ')
    out.append(twoArgs((i: Int, s: String) => i * 5)).append(' ')
    out.append(twoArgs((i: Int, s: String) => s + i)).append(' ')
    out.append(noArgs(() => 42)).append(' ')
    out.append(noArgs(() => true))
    out.toString
  }
}
