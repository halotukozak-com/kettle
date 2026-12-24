// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. A YAML document is parsed into nodes and read back.
import com.charleskorn.kaml.*

@main def use(): Unit =
  val node = Yaml.default.parseToYamlNode("name: kettle\ncount: 3\n")
  val map = node.asInstanceOf[YamlMap]
  assert(map.getScalar("name").content == "kettle")
  assert(map.getScalar("count").toInt() == 3)
  println("kaml: ok")
