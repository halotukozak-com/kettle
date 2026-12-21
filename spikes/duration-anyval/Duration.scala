package kotlin.time
import scala.annotation.targetName
class Duration(val rawValue: Long) extends AnyVal:
  @targetName("plus-LRDsOJo") def +(o: Duration): Duration = ???
  @targetName("getInWholeMilliseconds-impl") def inWholeMilliseconds: Long = ???
  @targetName("times-UwyO8pc") def *(n: Int): Duration = ???
object Duration:
  def seconds(i: Int): Duration = ???
