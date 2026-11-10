package kettle.consumer.arrow
import arrow.core.Ior

object IorMatchConsumer {
  def describe(i: Ior[String, Int]): String = i match {
    case Ior.Left(v) => "left:" + v
    case Ior.Right(v) => "right:" + v
    case Ior.Both(l, r) => "both:" + l + "/" + r
  }

  def run: String = {
    val l: Ior[String, Int] = Ior.Left[String]("boom")
    val r: Ior[String, Int] = Ior.Right[Int](7)
    val b: Ior[String, Int] = Ior.Both[String, Int]("boom", 7)
    List(describe(l), describe(r), describe(b)).mkString("|")
  }
}
