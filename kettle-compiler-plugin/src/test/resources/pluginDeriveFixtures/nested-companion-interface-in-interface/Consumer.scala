package kettle.consumer.nestedcomp

import kettle.nestedcomp.*

object Consumer {
  def run: String = {
    val store = Store.Builder.Companion.invoke[String, String]().capacity(3).build()
    store.size().toString
  }
}
