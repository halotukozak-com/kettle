package kettle.consumer

import kettle.annot.Defaults

@Defaults
class AllDefaults

@Defaults(count = 5)
class OneExplicit

@Defaults(name = "x", count = 7)
class BothExplicit

object DefaultsConsumer {
  private def show(c: Class[?]): String =
    val a = c.getAnnotation(classOf[Defaults])
    a.name + ":" + a.count.toString

  def run(): String =
    show(classOf[AllDefaults]) + "|" + show(classOf[OneExplicit]) + "|" + show(classOf[BothExplicit])
}
