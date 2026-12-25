// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. Cache events are built, compared and handed to a listener, and a cache
// is built with the builder declared inside the Cache interface and used through its members.
import io.github.reactivecircus.cache4k.*

@main def use(): Unit =
  val created = new CacheEvent.Created[String, String]("key", "value")
  assert(created.key == "key")
  assert(created.value == "value")
  assert(created == new CacheEvent.Created[String, String]("key", "value"))
  assert(created != new CacheEvent.Removed[String, String]("key", "value"))

  var seen = ""
  val listener: CacheEventListener[String, String] = event => seen = event.key
  listener.onEvent(created)
  assert(seen == "key")

  val events = scala.collection.mutable.ListBuffer.empty[String]
  val recording: CacheEventListener[String, String] = event => events += event.key
  val cache = Cache.Builder.Companion.invoke[String, String]().maximumCacheSize(10L).eventListener(recording).build()
  cache.put("a", "1")
  assert(cache.get("a") == "1")
  assert(cache.asMap().size == 1)
  cache.invalidate("a")
  assert(cache.asMap().isEmpty)
  assert(events.toList == List("a", "a"))
  println("cache4k: ok")
