package kettle.consumer.throwablesupertype

import kettle.sample.{Rejected, Wrapped, reject, wrap}

object Consumer {
  def run: String = {
    val caught =
      try reject("full")
      catch case e: Rejected => s"${e.reason}/${e.getMessage}"
    val asThrowable: Throwable = new Rejected("direct")
    val inner = new IllegalStateException("inner")
    val wrapped =
      try wrap("w", inner)
      catch case e: Wrapped => s"${e.getMessage}/${e.getCause.getMessage}/${e.getCause eq inner}/${e.label}"
    s"$caught|${asThrowable.getMessage}|$wrapped"
  }
}
