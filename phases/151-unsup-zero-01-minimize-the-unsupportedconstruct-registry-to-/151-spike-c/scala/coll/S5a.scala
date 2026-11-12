package coll5

case class P(x: Int)
object P:
  def apply(x: Int): P = new P(x + 1)
