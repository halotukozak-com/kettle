package kettle.consumer.extern1

import kettle.extern1.*

object Consumer {
  def run: String = {
    val top =
      try nativeAdd(1, 2).toString
      catch { case e: LinkageError => e.getClass.getSimpleName }
    val member =
      try Bridge().nativeTwice(1).toString
      catch { case e: LinkageError => e.getClass.getSimpleName }
    s"$top|$member|${Bridge().plain()}"
  }
}
