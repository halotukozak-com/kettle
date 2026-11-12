package coll2.client

object Use:
  def a: String = coll2.Merged.pick(List("a"))
  def b: String = coll2.Merged.pick(List(1, 2))
