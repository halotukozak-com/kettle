package kettle.consumer.names

import kettle.sample.{Base, Counter, Impl, Named, Person, Registry}

object MemberNames {
  def run: String = {
    val named: Named = new Person()
    val base: Base = new Impl()
    List(
      new Counter(1).`add one`(2).toString,
      Registry.`list all`(),
      named.`display name`(),
      base.`make value`().toString,
      base.`twice made`().toString
    ).mkString("|")
  }
}
