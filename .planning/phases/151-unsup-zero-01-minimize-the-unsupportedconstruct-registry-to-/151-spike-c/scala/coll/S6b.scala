package coll6

import scala.annotation.targetName

object C6Kt:
  @targetName("getFoo") val foo: Int = 1
  @targetName("foo") def foo(): Int = 2
