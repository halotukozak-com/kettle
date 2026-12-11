package kettle.consumer.okio

import okio.Path

object PathProbe:
  def run: String =
    val base = Path.get("/tmp/okio")(false)
    val child = base.resolve("a.txt")
    s"name=${child.name} parent=${child.parent} isAbsolute=${child.isAbsolute}"
