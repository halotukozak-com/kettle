package kettle.ref

class Aux(val w: Int, val h: Int):
  def this(w: Int) = this(w, 5)
  def widen(w: Int): Aux = new Aux(w, h)
  def area: Int = w * h

case class Defaulted(x: Int, y: Int = 2)

object AuxProbe:
  def run: Int = new Aux(3).area + Defaulted(1).copy(x = 10).x
