package kettle.consumer.reifiedvalueclasssignature

import kettle.sample.{Box, Holder, Id, both, boxed, paramOnly, returnOnly, withDefault}

object Consumer {
  def run: String =
    List(
      both[String](Id(7)).raw,
      returnOnly[String](1).raw,
      paramOnly[String](Id(3)),
      boxed[String](Box(2)).v,
      withDefault[String](Id(1)).raw,
      withDefault[String](Id(1), 2).raw,
      Holder.both[String](Id(2)).raw
    ).mkString("|")
}
