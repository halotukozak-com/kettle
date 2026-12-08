package kettle.consumer.shapeone
import kettle.shapeone.*

object Consumer:
  def run: String =
    val n = new Registry.Name(3)
    val viaType = (n: Any) match
      case m: Registry.Name => "type:" + m.v
      case _ => "other"
    val member = Registry.Name("s")
    List(viaType, member, Registry.Marker(), describe(n)).mkString("|")
