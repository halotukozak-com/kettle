package kettle.consumer.dollar
import kettle.dollar.*

object Consumer:
  def run: String =
    val fromObject = makeInObject("o")
    val multi = ClassHost.`$a$b`("m")
    List(fromObject.describe(), describeMulti(multi)).mkString(",")
