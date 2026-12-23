package kettle.consumer.anyvalnullclass

import kettle.anyvalnullclass.*

object Consumer:
  def run: String =
    val some = new Holder(Meters(3.0), null)
    val none = new Holder(null, Meters(1.5))
    some.count = Meters(9.0)
    none.tag = null
    List(
      some.om.nn.v,
      none.om == null,
      some.tag == null,
      none.tag == null,
      some.count.nn.v,
      none.count == null,
      some.pick(null, 4).nn.v,
      some.pick(Meters(2.0), 4).nn.v,
      some.pass(null) == null,
      some.pass(Meters(6.0)).nn.v,
      some.describe(null),
      some.describe(Meters(7.0)),
      makeHolder(5.0).om.nn.v,
      makeHolder(null).om == null,
      markWidth(Mark.WIDE),
      markWidth(Mark.NONE),
      Mark.WIDE.width.nn.v,
    ).mkString("|")
