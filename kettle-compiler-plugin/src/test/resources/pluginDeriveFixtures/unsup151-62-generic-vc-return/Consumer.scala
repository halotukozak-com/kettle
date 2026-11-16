package kettle.consumer.g62return

import kettle.sample.{Holder, make, makeBounded, makeInt, makeNested}

object Consumer {
  def run: String =
    List(
      make("a").v,
      makeInt(5).v + 1,
      makeNested("n").v.v,
      makeBounded("bb").v.length,
      new Holder().give("g").v
    ).mkString("|")
}
