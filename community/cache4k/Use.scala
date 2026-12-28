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
      0
    catch
      case failure: Throwable =>
        failure.printStackTrace()
        1
  System.out.flush()
  System.err.flush()
  Runtime.getRuntime.halt(status)

def dump(label: String): Unit =
  import scala.jdk.CollectionConverters.*
  val names = Thread.getAllStackTraces.asScala.keys.filter(t => !t.isDaemon && t != Thread.currentThread()).map(_.getName).toList
  System.err.println(s"DEBUG-NONDAEMON $label: $names")

def check(): Unit =
  dump("start")
  val created = new CacheEvent.Created[String, String]("key", "value")
  assert(created.key == "key")
  assert(created.value == "value")
  assert(created == new CacheEvent.Created[String, String]("key", "value"))
  assert(created != new CacheEvent.Removed[String, String]("key", "value"))

  dump("after events")
  var seen = ""
  val listener: CacheEventListener[String, String] = event => seen = event.key
  listener.onEvent(created)
  assert(seen == "key")

  dump("after listener")
  val events = scala.collection.mutable.ListBuffer.empty[String]
  val recording: CacheEventListener[String, String] = event => events += event.key
  val builder = Cache.Builder.Companion.invoke[String, String]()
  dump("after Builder.invoke")
  val cache = builder.maximumCacheSize(10L).eventListener(recording).build()
  dump("after build")
  cache.put("a", "1")
  assert(cache.get("a") == "1")
  assert(cache.asMap().size == 1)
  dump("after put/get/asMap")
  cache.invalidate("a")
  assert(cache.asMap().isEmpty)
  assert(events.toList == List("a", "a"))
  dump("end")
  println("cache4k: ok")
