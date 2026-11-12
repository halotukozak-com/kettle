package coll5

case class P(x: Int)
object P:
  def copy(p: P): P = p
  def apply(s: String): P = new P(s.length)
