// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. Cache events are built, compared and handed to a listener, and a cache
// is built with the builder declared inside the Cache interface and used through its members.
import io.github.reactivecircus.cache4k.*

// The program ends the JVM itself: after a cache is built the process did not exit once main returned (the CI step sat
// until its timeout), and halt does not wait for whatever keeps it alive. A failed assertion still exits non-zero.
@main def use(): Unit =
  val status =
    try
      check()
      import scala.jdk.CollectionConverters.*
      for (t, frames) <- Thread.getAllStackTraces.asScala.toList if !t.isDaemon && t != Thread.currentThread() do
        System.err.println(s"DEBUG-NONDAEMON ${t.getName} state=${t.getState} group=${t.getThreadGroup}")
        frames.foreach(f => System.err.println(s"DEBUG-NONDAEMON     at $f"))
      0
    catch
      case failure: Throwable =>
        failure.printStackTrace()
        1
  System.out.flush()
  System.err.flush()
  Runtime.getRuntime.halt(status)

def check(): Unit =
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
