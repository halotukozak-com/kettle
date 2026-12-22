package kettle.consumer.anyvalreified

import kettle.anyvalreified.*

object Consumer:
  def run: String =
    val none: Id | Null = null
    List(
      both[String](Id(7)).raw,
      returnOnly[String](1).raw,
      paramOnly[String](Id(3)),
      withDefault[String](Id(1)).raw,
      withDefault[String](Id(1), 2).raw,
      nullablePass[String](Id(1)).nn.raw,
      nullablePass[String](none) == null,
      Holder.both[String](Id(2)).raw,
    ).mkString("|")
