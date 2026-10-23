package kettle.ref

class Aux(val w: Int, val h: Int):
  def this(w: Int) = this(w, 5)
  def widen(w: Int): Aux = new Aux(w, h)
  def area: Int = w * h
