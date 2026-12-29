package kettle.consumer.crossconv

import halotukozak.kettle.runtime.*
import kettle.sample.{each, run2, seen, sinkFor, twice}

object Consumer {
  def run: String = {
    val out = new StringBuilder
    val callback: Int => Unit = i => { out.append(i).append('a'); () }
    each(2, block = callback)
    each(2, block = (i: Int) => out.append(i).append('v'))
    each(1, block = (i: Int) => { out.append(i).append('u'); () })
    val h = sinkFor("x")
    h(3)
    h.invoke(4)
    val doubled = twice()(21)
    val suspended = run2(1, i => i + 1)
    val suspendedNamed = run2(1, block = i => i + 2)
    List(out.toString, seen().toString, doubled.toString, suspended.toString, suspendedNamed.toString).mkString("|")
  }
}
