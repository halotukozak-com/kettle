package kettle.consumer.hostedgeneric

import kettle.sample.Sched
import scala.compiletime.constValueTuple
import scala.deriving.Mirror

object Consumer:
  def describe(d: Sched.Decision[String, String]): String = d match
    case c: Sched.Decision.Continue[String, String] => "continue:" + d.output + ":" + c.delay
    case x: Sched.Decision.Done[String, String]     => "done:" + d.output

  def run: String =
    val s = new Sched[String, String]()
    val m = summon[Mirror.SumOf[Sched.Decision[String, String]]]
    val labels = constValueTuple[m.MirroredElemLabels].toList.mkString(",")
    labels + "|" + describe(s.next("a", 5L)) + ";" + describe(s.next("b", 0L))
