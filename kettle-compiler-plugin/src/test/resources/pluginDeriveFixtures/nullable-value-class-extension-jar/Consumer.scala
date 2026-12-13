package kettle.consumer.nullablevalueclassextension

import kettle.sample.{Id, bump, orDefault, render}

object Consumer {
  def run: String = {
    val none: Id = null.asInstanceOf[Id]
    List(
      Id(7).bump(1).raw,
      none.bump(1) == null,
      Id(5).orDefault(9).raw,
      none.orDefault(9).raw,
      Id(4).render(2)
    ).mkString("|")
  }
}
