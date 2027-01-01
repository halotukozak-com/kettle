package kettle.consumer.anyvalstepsnull

import kettle.anyvalstepsnull.*

object Consumer:
  def run(): String =
    val m = Meters(2.5)
    val none = m.orNone(null)
    val some = m.orNone(Steps(5))
    val plain = Plain().orNone(Steps(1))
    val wait = m.wait(null)
    val waited = m.waited()
    s"${none == null}|${some != null}|${m.maybe() != null}|${m.tag != null}|${plain != null}|${wait == null}|${waited != null}"
