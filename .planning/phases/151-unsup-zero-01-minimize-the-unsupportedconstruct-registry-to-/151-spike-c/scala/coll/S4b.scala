package coll4

class Table:
  def get(i: Int): String = "g" + i
  def invoke(i: Int): String = "i" + i
  def apply(i: Int): String = get(i)
