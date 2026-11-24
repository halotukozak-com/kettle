package kettle.consumer.vcgenstring

import kettle.sample.{Doc, Tag, +, defaultTag, describe, shout, suffixed, text}

object TagUse:
  def run: String =
    val t = defaultTag()
    val doc = new Doc("d")
    List(
      text(shout(t)),
      describe(t),
      describe("x"),
      text(suffixed(t)(3)),
      (doc + t).title,
      (doc + "x").title,
      text(Tag("made")),
    ).mkString("|")
