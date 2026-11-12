package spike.client

import spike.Outer

object Use:
  def tag(): String = Outer.Registry.tag()
  def mode(): Outer.Mode = Outer.Mode.A
  def all(): Int = Outer.Mode.values.length
  def pick(m: Outer.Mode): Int = m match
    case Outer.Mode.A => 1
    case Outer.Mode.B => 2
