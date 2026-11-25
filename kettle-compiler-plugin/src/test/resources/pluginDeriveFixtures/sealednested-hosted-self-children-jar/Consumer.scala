package kettle.consumer.hostedself

import kettle.sample.Breaker
import scala.compiletime.constValueTuple
import scala.deriving.Mirror

object Consumer:
  def strategy(s: Breaker.Strategy): String = s match
    case c: Breaker.Strategy.Count  => "count:" + c.max + ":" + c.failures
    case w: Breaker.Strategy.Window => "window:" + w.millis

  def describe(s: Breaker.State): String = s match
    case c: Breaker.State.Closed   => "closed(" + strategy(c.strategy) + ")"
    case o: Breaker.State.Open     => "open:" + o.since + ":" + o.reason
    case h: Breaker.State.HalfOpen => "half:" + h.trials

  def run: String =
    val b = new Breaker("b")
    val m = summon[Mirror.SumOf[Breaker.Strategy]]
    val labels = constValueTuple[m.MirroredElemLabels].toList.mkString(",")
    val ordinals = List[Breaker.Strategy](b.counted(), b.windowed()).map(m.ordinal).mkString(",")
    val states = List(b.initial(), b.opened(), b.probing()).map(describe).mkString(";")
    labels + "|" + ordinals + "|" + states
