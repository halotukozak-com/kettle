package spike.client

import spike.*

object NameTop:
  def f(s: S): String = s match
    case _: PrivTop => "privtop"
    case _ => "other"
