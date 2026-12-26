package kettle.consumer.boundeddataapply

import kettle.sample.{EventAndArgument, Started, TransitionParams, started, transition}

object Consumer {
  def run: String = {
    val pair = EventAndArgument(started(), "arg")
    val params = TransitionParams(transition(), "forward", started(), "arg")
    List(
      pair.event.name,
      pair.argument,
      params.transition.label,
      params.direction,
      params.event.name
    ).mkString(":")
  }
}
