package kettle.consumer.mapstar

import kettle.sample.{entryKey, keysMutable, keysRo, leading, lookup, nested, pairFirst, propCount, taggedFirst, Tagged}

object Consumer {
  def run: String = {
    val counts = new java.util.HashMap[String, Integer]()
    counts.put("a", Integer.valueOf(1))
    counts.put("b", Integer.valueOf(2))
    val names = new java.util.HashMap[Integer, String]()
    names.put(Integer.valueOf(1), "one")
    val rows = java.util.List.of[java.util.Map[String, ?]](counts, java.util.Map.of("x", "y"))
    val looked: java.util.Map[String, ?] = lookup(java.util.Map.of("k", Integer.valueOf(7)))
    List(
      keysRo(counts),
      keysMutable(counts),
      leading(names),
      nested(rows),
      looked.size,
      pairFirst(new kotlin.Pair("p", Integer.valueOf(1))),
      entryKey(java.util.Map.entry("e", Integer.valueOf(1))),
      taggedFirst(new Tagged("t", Integer.valueOf(1))),
      propCount(counts)
    ).mkString(",")
  }
}
