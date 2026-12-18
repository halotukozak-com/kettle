package kettle.consumer.jackson

import org.http4k.format.Jackson

object AsAProbe:
  def run: String =
    val longs = Jackson.asA[java.util.List[java.lang.Long]](Jackson.parse("[1, 2]"))()
    val nested = Jackson.asA[java.util.Map[String, java.util.List[java.lang.Long]]](Jackson.parse("""{"a": [3]}"""))()
    longs.get(0).getClass.getName + "\n" + nested.get("a").get(0).getClass.getName
