package kettle.consumer.arrow
import com.example.arrowglue.{bothScores, noScores, oneScore}
import arrow.core.Ior

object IorConsumer {
  def describe(i: Ior[String, Int]): String = i match {
    case Ior.Left(note) => "Left(" + note + ")"
    case Ior.Right(total) => "Right(" + total + ")"
    case Ior.Both(note, total) => "Both(" + note + "," + total + ")"
  }
  def run(): String = describe(noScores()) + "|" + describe(oneScore(5)) + "|" + describe(bothScores(3, 4))
}
