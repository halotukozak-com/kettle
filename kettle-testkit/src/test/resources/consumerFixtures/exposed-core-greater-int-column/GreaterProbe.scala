package kettle.consumer.exposed

import org.jetbrains.exposed.v1.core.*

object Scores extends Table("scores"):
  val points = integer("points")

object GreaterProbe:
  def run: String =
    greater(Scores.points)(5).getClass.getSimpleName
