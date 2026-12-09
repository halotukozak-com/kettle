package kettle.consumer.companionconstructor
import kettle.companionconstructor.*

object Consumer:
  def run: String =
    val viaNew = new Counter(3)
    val viaCreator = Counter(4)
    s"${viaNew.start}${viaCreator.start}${Counter.zero().start}${Counter.label}"
