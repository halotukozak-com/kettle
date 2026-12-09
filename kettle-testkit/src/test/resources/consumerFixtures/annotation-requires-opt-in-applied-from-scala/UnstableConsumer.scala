package kettle.consumer

import kettle.annot.{Unstable, UnstableApi}

@Unstable
class MarkedUnstable

object UnstableConsumer {
  def run(): String =
    new UnstableApi().call() + "|" + classOf[MarkedUnstable].isAnnotationPresent(classOf[Unstable]).toString
}
