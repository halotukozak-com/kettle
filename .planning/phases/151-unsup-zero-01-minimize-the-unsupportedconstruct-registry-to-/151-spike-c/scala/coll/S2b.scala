package coll2

import scala.annotation.targetName

object Merged:
  def pick(xs: List[String]): String = "s" + xs.size
  @targetName("pick$C2b")
  def pick(xs: List[Int]): String = "i" + xs.size
