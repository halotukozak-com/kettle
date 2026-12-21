package use
import kotlin.time.Duration
import lib.LibS
object Use:
  def run(): String =
    val d = Duration.seconds(5)
    val e = d + d
    val list = new java.util.ArrayList[Duration](); list.add(d); list.add(e)
    val sl = List(d, e)
    s"plus=${e.inWholeMilliseconds} twice=${LibS.twice(d).inWholeMilliseconds} total=${LibS.total(list).inWholeMilliseconds} " +
    s"doubled=${LibS.doubled(list).get(1).inWholeMilliseconds} eq=${d == Duration.seconds(5)} mk=${LibS.mk(7).inWholeMilliseconds} " +
    s"millis=${LibS.millisOf(d)} times=${(d * 3).inWholeMilliseconds} scalaList=${sl.head.inWholeMilliseconds} str=$d"
  def main(a: Array[String]): Unit = println(run())
