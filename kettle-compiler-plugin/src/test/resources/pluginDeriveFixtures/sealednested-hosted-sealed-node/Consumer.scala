package kettle.consumer.hostedsealednode

import kettle.sample.Target
import scala.compiletime.constValueTuple
import scala.deriving.Mirror

object Consumer:
  def fociOf(w: Target.WithFoci): String = String.join("/", w.foci)

  def describe(t: Target): String = t match
    case c: Target.Copy  => "copy:" + c.n
    case i: Target.Iso   => "iso:" + fociOf(i)
    case l: Target.Lens  => "lens:" + fociOf(l) + ":" + l.tag
    case p: Target.Prism => "prism:" + fociOf(p) + ":" + p.total

  def kind(w: Target.WithFoci): String = w match
    case _: Target.Iso   => "iso"
    case _: Target.Lens  => "lens"
    case _: Target.Prism => "prism"

  def run: String =
    val m = summon[Mirror.SumOf[Target]]
    val labels = constValueTuple[m.MirroredElemLabels].toList.mkString(",")
    val all = List(
      Target.ofCopy(1),
      Target.ofIso(java.util.List.of("a", "b")),
      Target.ofLens(java.util.List.of("c")),
      Target.ofPrism(java.util.List.of("d", "e", "f")),
    )
    labels + "|" + all.map(describe).mkString(";") + "|" + kind(Target.ofLens(java.util.List.of("x", "y")))
