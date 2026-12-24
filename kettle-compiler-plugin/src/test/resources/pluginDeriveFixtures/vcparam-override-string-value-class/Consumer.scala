package kettle.consumer.vcparam

import kettle.sample.*

final class ScalaHandler extends Handler {
  override def handle(tag: Tag): String = "scala:" + tag.raw

  override def fallback(): Tag = Tag("scala-none")
}

final class ScalaNamer extends Namer {
  def name(tag: Tag): String = "named:" + tag.raw

  override def prefixed(tag: Tag): String = "scala-" + super.prefixed(tag)
}

object Consumer {
  def run: String = List(
    runHandler(new Handler),
    runHandler(new ScalaHandler),
    runNamer(new ScalaNamer)
  ).mkString("|")
}
