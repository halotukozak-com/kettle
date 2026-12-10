package kettle.consumer.gvcctormulti

import kettle.sample.{Base, Both, Derived, box}

class FromScala(b: kettle.sample.Box[String]) extends Base(b)

object Consumer {
  def run: String = {
    val both = new Both(box("x"), "t", box(7))
    val derived = new Derived(box("d"), 2)
    val fromScala = new FromScala(box("s"))
    List(both.describe(), derived.derivedDescribe(), fromScala.baseDescribe()).mkString("|")
  }
}
