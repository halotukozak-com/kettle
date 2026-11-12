package coll4.client

object Use:
  def viaApply(t: coll4.Table): String = t(1)
  def viaGet(t: coll4.Table): String = t.apply(1)
