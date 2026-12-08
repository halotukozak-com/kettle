package kettle.shapefive.lib

import kettle.shapefive.*

val theSolo: Solo.type = Solo

def soloOf(s: Solo.type): Greeter = s

class Echo(val inner: Greeter) extends Greeter:
  def greet(): String = "echo:" + inner.greet()

def describe(l: Level): String = l match
  case Level.Low => "lib-low"
  case h: Level.High => "lib-high" + h.n

def entry(n: Int): Registry.Entry = new Registry.Entry(n)

def viaFactory: Greeter = Base.Factory
