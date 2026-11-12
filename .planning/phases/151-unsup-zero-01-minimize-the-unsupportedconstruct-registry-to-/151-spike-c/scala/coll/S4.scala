package coll4

import scala.annotation.targetName

class Table:
  @targetName("get") def apply(i: Int): String = "g" + i
  @targetName("invoke") def apply(i: Int): String = "i" + i
