// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. Persistent collections are built, updated and read back.
import kotlinx.collections.immutable.*

@main def use(): Unit =
  val empty = persistentListOf[String]()
  assert(empty.isEmpty)
  val list = empty.add("a").add("b").add("c")
  assert(list.size == 3)
  assert(empty.size == 0)
  assert(list.get(1) == "b")
  assert(list.removeAt(0).get(0) == "b")
  assert(list.set(2, "z").get(2) == "z")

  val set = persistentSetOf[Int]().add(1).add(2).add(2)
  assert(set.size == 2)
  assert(set.contains(2))
  assert(!set.remove(1).contains(1))

  val map = persistentMapOf[String, Int]().put("one", 1).put("two", 2)
  assert(map.size == 2)
  assert(map.get("two") == 2)
  assert(map.remove("one").size == 1)

  val builder = list.builder()
  builder.add("d")
  assert(builder.build().size == 4)
  assert(list.size == 3)
  println("kotlinx-collections-immutable: ok")
