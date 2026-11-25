package kettle.consumer.hostedsiblingobject

import kettle.sample.Pipeline

object Consumer:
  def describe(s: Pipeline.Step): String = s match
    case Pipeline.Start   => "start"
    case r: Pipeline.Run  => "run:" + r.times + ":" + r.note + ":" + s.label
    case e: Pipeline.Stop => "stop:" + e.code + ":" + e.clean + ":" + s.label

  def run: String =
    val p = new Pipeline("p")
    List(p.first(), p.running(), p.stopped()).map(describe).mkString(";")
