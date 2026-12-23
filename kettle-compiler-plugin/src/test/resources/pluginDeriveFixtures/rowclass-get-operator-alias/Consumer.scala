package kettle.consumer.rowclass

import kettle.sample.*

object Consumer:
  def run: String =
    val byKey: User = Users(Key[Int](1, Users.table))
    val byId: User = Users(2)
    s"${byKey.key.value}|${byId.key.value}|${Users.get(3).key.value}"
