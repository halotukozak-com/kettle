package spike.client

import spike.*

object Partial:
  def f(s: S): String = s match
    case _: S.Pub => "pub"
    case _: Top => "top"
