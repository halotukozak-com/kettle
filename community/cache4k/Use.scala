// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. Cache events are built, compared and handed to a listener.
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
  println("cache4k: ok")
