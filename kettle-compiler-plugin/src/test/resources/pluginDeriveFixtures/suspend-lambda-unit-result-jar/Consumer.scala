package kettle.consumer.suspendunitjar

import halotukozak.kettle.runtime.*
import kettle.sample.{eachS, onceS, valueS}

object Consumer {
  def run: String = {
    val out = new StringBuilder
    val count = eachS(2, block = i => { out.append(i); () })
    val scaled = eachS(2, 10, i => { out.append(i); () })
    val unit = onceS(() => { out.append("once"); () })
    val value = valueS(() => 41)
    val typed = eachS(1, block = (i: Int) => { out.append(i); () })
    s"$count|$scaled|$unit|$value|$typed|${out.toString}"
  }
}
