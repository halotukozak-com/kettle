package kettle.consumer.nullableunit

import kettle.sample.*

object Consumer:
  def run: String =
    val registry = new Registry(true)
    val viaExtension = registry.register("extension")
    val viaMember = registry.add("member")
    registry.open_=(false)
    val refused = registry.register("ignored")
    s"${viaExtension != null}:${viaMember != null}:${refused == null}:${registry.names.size}"
