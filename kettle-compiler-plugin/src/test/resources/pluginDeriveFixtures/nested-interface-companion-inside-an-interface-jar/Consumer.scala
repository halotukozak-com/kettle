package kettle.consumer.nested.cache

import kettle.nested.cache.Cache

object Consumer {
  def run: String = {
    val builder = Cache.Builder.Companion.invoke[String, String]()
    builder.build().size().toString
  }
}
