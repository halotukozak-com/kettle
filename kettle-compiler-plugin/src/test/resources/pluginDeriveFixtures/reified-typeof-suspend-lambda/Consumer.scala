package kettle.consumer.reifiedtypeofsuspendlambda

import kettle.sample.routes.{Reply, expectedInt, expectedList, expectedString, routeOrRaise}

object Consumer {
  private def same(actual: Reply, expected: Reply): String =
    s"${actual.label == expected.label},${actual.kType == expected.kType},${actual.kType.hashCode == expected.kType.hashCode}"

  def run: String = List(
    same(routeOrRaise[String]("get", 200).call("body"), expectedString()),
    same(routeOrRaise[Int]("put", 201).call("body"), expectedInt()),
    same(routeOrRaise[java.util.List[String]]("post", 202).call("body"), expectedList())
  ).mkString("|")
}
