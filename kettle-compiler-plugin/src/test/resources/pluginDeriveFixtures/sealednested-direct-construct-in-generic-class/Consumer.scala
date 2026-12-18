package kettle.consumer.hostedgenericdirect

import kettle.sample.Sched

object Consumer:
  def run: String =
    val done = new Sched.Decision.Done[String, String]("x")
    val cont = new Sched.Decision.Continue[String, String]("y", 3L)
    val module = Class.forName("kettle.sample.Sched$Decision$").getField("MODULE$").get(null)
    done.output + ":" + cont.output + ":" + cont.delay + ":" + (module eq Sched.Decision)
