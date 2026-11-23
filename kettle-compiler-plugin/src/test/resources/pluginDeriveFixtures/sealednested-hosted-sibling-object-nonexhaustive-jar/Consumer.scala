package kettle.consumer.hostedsiblingobjectbad

import kettle.sample.Pipeline

object Consumer:
  def describe(s: Pipeline.Step): String = s match
    case r: Pipeline.Run  => "run"
    case e: Pipeline.Stop => "stop"
