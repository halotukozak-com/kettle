package kettle.consumer.http4k

object PathOfProbe {
  def go(): String = {
    val lens = org.http4k.lens.Path.of("id", "", java.util.Collections.emptyMap())
    val setField = Class.forName("org.http4k.lens.BiDiPathLensSpec").getDeclaredField("set")
    setField.setAccessible(true)
    val realPath = Class.forName("org.http4k.lens.Path").getField("INSTANCE").get(null)
    val sameSet = setField.get(org.http4k.lens.Path) eq setField.get(realPath)
    s"${lens.meta.location}|${lens.meta.name}|sameSet=$sameSet"
  }
}
