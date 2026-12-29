package kettle.consumer.unitalready

import halotukozak.kettle.runtime.*
import kettle.sample.{each, pair, thunk}

object Consumer {
  def run: String = {
    val out = new StringBuilder
    val callback: Int => Unit = i => { out.append(i).append('a'); () }
    val twoArg: (Int, Int) => Unit = (a, b) => { out.append(a + b).append('b'); () }
    val noArg: () => Unit = () => { out.append('c'); () }

    each(2, block = (i: Int) => { out.append(i).append('d'); () })
    each(1, (i: Int) => { out.append(i).append('e'); () })
    each(1, 5, (i: Int) => { out.append(i).append('f'); () })
    each(1)((i: Int) => { out.append(i).append('g'); () })

    each(1, block = callback)
    each(1, callback)
    each(1, 2, callback)
    each(1)(callback)

    pair(1, block = (a: Int, b: Int) => { out.append(a + b).append('h'); () })
    pair(1, (a: Int, b: Int) => { out.append(a + b).append('i'); () })
    pair(1, 2, twoArg)
    pair(1, block = twoArg)
    pair(1)(twoArg)

    thunk(block = () => { out.append('j'); () })
    thunk(2, noArg)
    thunk(noArg)
    thunk(block = noArg)

    each(1, block = (i: Int) => out.append(i).append('k'))
    each(1, (i: Int) => out.append(i).append('l'))
    each(1)((i: Int) => out.append(i).append('m'))
    pair(1, block = (a: Int, b: Int) => out.append(a + b).append('n'))
    pair(1)((a: Int, b: Int) => out.append(a + b).append('o'))
    thunk(block = () => out.append('p'))
    thunk(() => out.append('q'))
    out.toString
  }
}
