package spike.client

import spike.*

object NameIt:
  def f(s: S): String = s match
    case _: S.Priv => "priv"
    case _ => "other"
