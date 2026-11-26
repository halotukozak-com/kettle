package kettle.consumer.abstractvcmember

import kettle.sample.{Accumulate, Nel, drive, kotlinAccumulate, nelOf}
import scala.jdk.CollectionConverters.*

final class ScalaAccumulate extends Accumulate[String] {
  def accumulateAll(errors: Nel[String]): String = "scala:" + errors.all.asScala.mkString(",")
}

object Consumer {
  def run: String = {
    val errors = nelOf("a", java.util.List.of("b"))
    List(
      kotlinAccumulate().accumulateAll(errors),
      drive(kotlinAccumulate()),
      new ScalaAccumulate().accumulateAll(errors),
      drive(new ScalaAccumulate())
    ).mkString("|")
  }
}
